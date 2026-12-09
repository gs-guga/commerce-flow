
package dev.commerceflow.identity_service.config;

import dev.commerceflow.identity_service.controller.UserController;
import dev.commerceflow.identity_service.exception.GlobalExceptionHandler;
import dev.commerceflow.identity_service.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    @Test
    void shouldRejectRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService);
    }

    @Test
    void shouldAllowRequestWithValidToken() throws Exception {
        Instant now = Instant.now();

        Jwt jwt = Jwt.withTokenValue("valid-token")
                .header("alg", "HS256")
                .subject("usuario@commerceflow.com")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .build();

        when(jwtDecoder.decode("valid-token")).thenReturn(jwt);
        when(userService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk());

        verify(userService).findAll();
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
