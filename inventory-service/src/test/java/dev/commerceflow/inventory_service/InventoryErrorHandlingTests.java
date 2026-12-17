
package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.config.SecurityConfig;
import dev.commerceflow.inventory_service.controller.InventoryController;
import dev.commerceflow.inventory_service.dto.CreateInventoryItemRequest;
import dev.commerceflow.inventory_service.dto.CreateInventoryReservationRequest;
import dev.commerceflow.inventory_service.exception.GlobalExceptionHandler;
import dev.commerceflow.inventory_service.exception.InsufficientInventoryException;
import dev.commerceflow.inventory_service.exception.InvalidReservationException;
import dev.commerceflow.inventory_service.exception.ProductNotFoundException;
import dev.commerceflow.inventory_service.service.InventoryService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InventoryController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
class InventoryErrorHandlingTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService inventoryService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private final UUID productId = UUID.randomUUID();
    private final UUID reservationId = UUID.randomUUID();

    private RequestPostProcessor customer() {
        return jwt().authorities(
                new SimpleGrantedAuthority("ROLE_CUSTOMER")
        );
    }

    private RequestPostProcessor admin() {
        return jwt().authorities(
                new SimpleGrantedAuthority("ROLE_ADMIN")
        );
    }

    @Test
    void shouldReturnProblemDetailWhenProductDoesNotExist()
            throws Exception {

        when(inventoryService.createInventoryItem(
                any(CreateInventoryItemRequest.class)
        )).thenThrow(new ProductNotFoundException());

        mockMvc.perform(post("/api/inventory")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": "%s",
                                    "quantityOnHand": 10
                                }
                                """.formatted(productId)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.title").value("Product not found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail")
                        .value("Product was not found in Catalog Service."));
    }

    @Test
    void shouldReturnProblemDetailWhenInventoryIsInsufficient()
            throws Exception {

        String idempotencyKey = "insufficient-stock-test";

        when(inventoryService.createReservation(
                eq(productId),
                any(CreateInventoryReservationRequest.class),
                eq(idempotencyKey)
        )).thenThrow(new InsufficientInventoryException());

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .with(customer())
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 10
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.title")
                        .value("Insufficient inventory"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void shouldReturnProblemDetailWhenReservationIsInvalid()
            throws Exception {

        when(inventoryService.releaseReservation(reservationId))
                .thenThrow(new InvalidReservationException());

        mockMvc.perform(post(
                        "/api/inventory/reservations/{reservationId}/release",
                        reservationId
                ).with(admin()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title")
                        .value("Invalid reservation"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void shouldReturnValidationDetailsWhenReservationQuantityIsInvalid()
            throws Exception {

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .with(customer())
                        .header("Idempotency-Key", "invalid-quantity-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors[0].field").value("quantity"));
    }

    @Test
    void shouldRejectMovementWithInconsistentAdjustmentDirection()
            throws Exception {

        mockMvc.perform(post(
                        "/api/inventory/{productId}/movements",
                        productId
                )
                        .with(admin())
                        .header("Idempotency-Key", "invalid-direction-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "type": "ENTRY",
                                    "adjustmentDirection": "INCREASE",
                                    "quantity": 5,
                                    "reason": "Invalid direction"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void shouldReturnBadRequestWhenRequestHeaderIsMissing()
            throws Exception {

        mockMvc.perform(post(
                        "/api/inventory/{productId}/movements",
                        productId
                )
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "type": "ENTRY",
                                    "quantity": 5,
                                    "reason": "Missing idempotency key"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title")
                        .value("Required header missing"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shouldNotExposeInternalDetailsForUnexpectedErrors()
            throws Exception {

        when(inventoryService.findByProductId(productId))
                .thenThrow(new IllegalStateException(
                        "database-password=internal-secret"
                ));

        mockMvc.perform(get(
                        "/api/inventory/{productId}",
                        productId
                ).with(customer()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title")
                        .value("Internal server error"))
                .andExpect(jsonPath("$.detail")
                        .value("An unexpected internal error occurred."));
    }

    @Test
    void shouldReturnBadRequestForMalformedJson()
            throws Exception {

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .with(customer())
                        .header("Idempotency-Key", "malformed-json-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title")
                        .value("Invalid request body"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shouldNotExposeResponseStatusExceptionReason()
            throws Exception {

        when(inventoryService.findByProductId(productId))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "database-password=internal-secret"
                ));

        mockMvc.perform(get(
                        "/api/inventory/{productId}",
                        productId
                ).with(customer()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value(
                        "The request conflicts with the current resource state."
                ))
                .andExpect(content().string(
                        org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString("internal-secret")
                        )
                ));
    }
}
