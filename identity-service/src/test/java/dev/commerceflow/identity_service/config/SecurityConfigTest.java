

package dev.commerceflow.identity_service.config;

import dev.commerceflow.identity_service.controller.UserController;
import dev.commerceflow.identity_service.exception.GlobalExceptionHandler;
import dev.commerceflow.identity_service.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static final String USER_ID =
            "4b6b8a18-d6fb-4a49-a631-6ae010cbef83";

    private void mockJwt(String token, String role) {
        Instant now = Instant.now();

        Jwt jwt = Jwt.withTokenValue(token)
                .header("alg", "HS256")
                .subject("usuario@commerceflow.com")
                .claim("role", role)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .build();

        when(jwtDecoder.decode(token)).thenReturn(jwt);
    }

    @Test
    void shouldRejectRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService);
    }

    @Test
    void shouldAllowRequestWithAdminToken() throws Exception {
        mockJwt("admin-token", "ADMIN");

        when(userService.findAll()).thenReturn(java.util.List.of());

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer admin-token"))
                .andExpect(status().isOk());

        verify(userService).findAll();
    }

    @Test
    void shouldRejectRequestWithCustomerToken() throws Exception {
        mockJwt("customer-token", "CUSTOMER");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer customer-token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    void shouldRejectCustomerWhenFindingUserById() throws Exception {
        mockJwt("customer-token", "CUSTOMER");

        mockMvc.perform(get("/api/users/" + USER_ID)
                        .header("Authorization", "Bearer customer-token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    void shouldRejectCustomerWhenUpdatingUser() throws Exception {
        mockJwt("customer-token", "CUSTOMER");

        mockMvc.perform(put("/api/users/" + USER_ID)
                        .header("Authorization", "Bearer customer-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Unauthorized Update",
                                    "email": "customer@commerceflow.com"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    void shouldRejectCustomerWhenDeletingUser() throws Exception {
        mockJwt("customer-token", "CUSTOMER");

        mockMvc.perform(delete("/api/users/" + USER_ID)
                        .header("Authorization", "Bearer customer-token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    void shouldRejectRequestWithInvalidToken() throws Exception {
        when(jwtDecoder.decode("invalid-token"))
                .thenThrow(new org.springframework.security.oauth2.jwt.BadJwtException(
                        "Invalid token"
                ));

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService);
    }
}
