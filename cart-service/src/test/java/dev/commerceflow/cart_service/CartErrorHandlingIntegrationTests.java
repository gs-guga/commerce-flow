package dev.commerceflow.cart_service;

import dev.commerceflow.cart_service.client.CatalogProductClient;
import dev.commerceflow.cart_service.client.CatalogProductResponse;
import dev.commerceflow.cart_service.client.InventoryAvailabilityClient;
import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.exception.ActiveCartNotFoundException;
import dev.commerceflow.cart_service.exception.CatalogProductNotFoundException;
import dev.commerceflow.cart_service.exception.CartItemNotFoundException;
import dev.commerceflow.cart_service.exception.EmptyCartCannotBeCompletedException;
import dev.commerceflow.cart_service.repository.CartRepository;
import dev.commerceflow.cart_service.service.CartLifecycleService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

@CartIntegrationTest
@AutoConfigureMockMvc
@Transactional
class CartErrorHandlingIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CartRepository cartRepository;

    @MockitoBean
    private CartLifecycleService cartLifecycleService;

    @MockitoBean
    private CatalogProductClient catalogProductClient;

    @MockitoBean
    private InventoryAvailabilityClient inventoryAvailabilityClient;

    @Test
    void shouldReturnProblemDetailWhenValidationFails()
            throws Exception {

        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": null,
                                    "quantity": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(2));
    }

    @Test
    void shouldReturnProblemDetailWhenJsonIsMalformed()
            throws Exception {

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void shouldReturnBadRequestWhenPathVariableIsInvalid()
            throws Exception {

        mockMvc.perform(put(
                        "/api/cart/active/items/not-a-uuid"
                )
                        .with(authenticatedAs(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 1
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void shouldReturnNotFoundWhenUserHasNoActiveCart()
            throws Exception {

        UUID userId = UUID.randomUUID();

        when(cartLifecycleService.getActiveCart(userId))
                .thenThrow(new ActiveCartNotFoundException());

        mockMvc.perform(get("/api/cart/active")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("ACTIVE_CART_NOT_FOUND"));
    }

    @Test
    void shouldReturnNotFoundWhenCartItemDoesNotExist()
            throws Exception {

        UUID userId = UUID.randomUUID();

        Cart cart = cartRepository.saveAndFlush(new Cart(userId));

        UUID productId = UUID.randomUUID();

        mockMvc.perform(delete(
                        "/api/cart/active/items/{productId}",
                        productId
                )
                        .with(authenticatedAs(userId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("CART_ITEM_NOT_FOUND"));
    }

    @Test
    void shouldReturnConflictWhenCompletingEmptyCart()
            throws Exception {

        UUID userId = UUID.randomUUID();

        when(cartLifecycleService.completeActiveCart(userId))
                .thenThrow(new EmptyCartCannotBeCompletedException());

        mockMvc.perform(post("/api/cart/active/complete")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("EMPTY_CART_CANNOT_BE_COMPLETED"));
    }

    @Test
    void shouldReturnNotFoundWhenCatalogProductDoesNotExist()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        cartRepository.saveAndFlush(new Cart(userId));

        when(catalogProductClient.getProduct(productId))
                .thenThrow(new CatalogProductNotFoundException(productId));

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value(
                        "The requested product was not found in the Catalog Service."
                ));
    }

    @Test
    void shouldNotExposeInternalStockDetails()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        cartRepository.saveAndFlush(new Cart(userId));

        when(catalogProductClient.getProduct(productId))
                .thenReturn(productResponse(productId));

        when(inventoryAvailabilityClient.getAvailableQuantity(
                any(UUID.class),
                any(String.class)
        )).thenReturn(1L);

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("INSUFFICIENT_CART_STOCK"))
                .andExpect(jsonPath("$.detail").value(
                        "The requested quantity exceeds the available stock."
                ))
                .andExpect(content().string(
                        not(containsString(productId.toString()))
                ));
    }

    @Test
    void shouldReturnSanitizedResponseWhenInventoryIsUnavailable()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        cartRepository.saveAndFlush(new Cart(userId));

        when(catalogProductClient.getProduct(productId))
                .thenReturn(productResponse(productId));

        when(inventoryAvailabilityClient.getAvailableQuantity(
                any(UUID.class),
                any(String.class)
        )).thenThrow(new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Internal inventory connection details"
        ));

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 1)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code")
                        .value("DEPENDENCY_UNAVAILABLE"))
                .andExpect(jsonPath("$.detail").value(
                        "A required service is temporarily unavailable."
                ))
                .andExpect(content().string(
                        not(containsString("Internal inventory"))
                ));
    }

    @Test
    void shouldReturnProblemDetailWhenAuthenticationIsMissing()
            throws Exception {

        mockMvc.perform(get("/api/cart/active"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.code")
                        .value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void shouldReturnProblemDetailWhenUserDoesNotHavePermission()
            throws Exception {

        mockMvc.perform(get("/api/cart/active")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_GUEST")
                        )))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void shouldNotExposeDetailsOfUnexpectedExceptions()
            throws Exception {

        UUID userId = UUID.randomUUID();

        when(cartLifecycleService.getActiveCart(userId))
                .thenThrow(new IllegalStateException(
                        "Sensitive database connection details"
                ));

        mockMvc.perform(get("/api/cart/active")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value(
                        "An unexpected error occurred."
                ))
                .andExpect(content().string(
                        not(containsString("Sensitive database"))
                ));
    }

    private CatalogProductResponse productResponse(UUID productId) {
        return new CatalogProductResponse(
                productId,
                "CF-TEST-001",
                "Produto de Teste",
                new BigDecimal("29.90"),
                true
        );
    }

    private String addItemRequest(UUID productId, int quantity) {
        return """
                {
                    "productId": "%s",
                    "quantity": %d
                }
                """.formatted(productId, quantity);
    }

    private RequestPostProcessor authenticatedAs(UUID userId) {
        return jwt()
                .jwt(jwt -> jwt
                        .claim("userId", userId.toString())
                        .claim("role", "CUSTOMER")
                )
                .authorities(
                        new SimpleGrantedAuthority("ROLE_CUSTOMER")
                );
    }
}