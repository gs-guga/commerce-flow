package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.config.SecurityConfig;
import dev.commerceflow.inventory_service.controller.InventoryController;
import dev.commerceflow.inventory_service.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InventoryController.class)
@Import(SecurityConfig.class)
class InventorySecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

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
    void shouldRejectRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/inventory"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowCustomerToReadInventory() throws Exception {
        mockMvc.perform(get("/api/inventory/{productId}", productId)
                        .with(customer()))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectCustomerWhenReadingMovementHistory() throws Exception {
        mockMvc.perform(get(
                        "/api/inventory/{productId}/movements",
                        productId
                ).with(customer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminToReadMovementHistory() throws Exception {
        mockMvc.perform(get(
                        "/api/inventory/{productId}/movements",
                        productId
                ).with(admin()))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectCustomerWhenCreatingInventory() throws Exception {
        mockMvc.perform(post("/api/inventory")
                        .with(customer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": "%s",
                                    "quantityOnHand": 10
                                }
                                """.formatted(productId)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminToCreateInventory() throws Exception {
        mockMvc.perform(post("/api/inventory")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": "%s",
                                    "quantityOnHand": 10
                                }
                                """.formatted(productId)))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldRejectCustomerWhenCreatingMovement() throws Exception {
        mockMvc.perform(post(
                        "/api/inventory/{productId}/movements",
                        productId
                )
                        .with(customer())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "type": "ENTRY",
                                    "quantity": 5,
                                    "reason": "Security test"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminToCreateMovement() throws Exception {
        mockMvc.perform(post(
                        "/api/inventory/{productId}/movements",
                        productId
                )
                        .with(admin())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "type": "ENTRY",
                                    "quantity": 5,
                                    "reason": "Security test"
                                }
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldAllowCustomerToCreateReservation() throws Exception {
        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .with(customer())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 1
                                }
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldRejectCustomerWhenReleasingReservation() throws Exception {
        mockMvc.perform(post(
                        "/api/inventory/reservations/{reservationId}/release",
                        reservationId
                ).with(customer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminToReleaseReservation() throws Exception {
        mockMvc.perform(post(
                        "/api/inventory/reservations/{reservationId}/release",
                        reservationId
                ).with(admin()))
                .andExpect(status().isOk());
    }

    @Test
    void shouldConvertRoleClaimToSpringAuthority() {
        Jwt jwtToken = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .claim("role", "ADMIN")
                .build();

        var authentication = jwtAuthenticationConverter.convert(jwtToken);

        assertTrue(authentication.getAuthorities().contains(
                new SimpleGrantedAuthority("ROLE_ADMIN")
        ));
    }
}
