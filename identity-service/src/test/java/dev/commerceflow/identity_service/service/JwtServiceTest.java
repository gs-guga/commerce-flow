
package dev.commerceflow.identity_service.service;

import dev.commerceflow.identity_service.entity.Role;
import dev.commerceflow.identity_service.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class JwtServiceTest {

    private JwtEncoder jwtEncoder;
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtEncoder = mock(JwtEncoder.class);
        jwtService = new JwtService(jwtEncoder, 900L);
    }

    @Test
    void shouldGenerateToken() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("teste@email.com");
        user.setRole(Role.CUSTOMER);

        Jwt jwt = Jwt.withTokenValue("fake-jwt-token")
                .header("alg", "HS256")
                .claim("sub", user.getEmail())
                .claim("userId", user.getId().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .build();

        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(jwt);

        String token = jwtService.generateToken(user);

        assertEquals("fake-jwt-token", token);
        verify(jwtEncoder).encode(any(JwtEncoderParameters.class));
    }

    @Test
    void shouldUseConfiguredExpiration() {
        assertEquals(900L, jwtService.getExpiration());
    }

    @Test
    void shouldGenerateTokenWithCorrectClaims() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("teste@email.com");
        user.setRole(Role.CUSTOMER);

        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenAnswer(invocation -> {
                    JwtEncoderParameters parameters = invocation.getArgument(0);
                    JwtClaimsSet claims = parameters.getClaims();

                    assertEquals(
                            "http://commerce-flow-identity",
                            claims.getIssuer().toString()
                    );
                    assertEquals(user.getEmail(), claims.getSubject());
                    assertEquals(user.getId().toString(),
                            claims.getClaim("userId"));

                    assertNotNull(claims.getIssuedAt());
                    assertNotNull(claims.getExpiresAt());

                    return Jwt.withTokenValue("fake-jwt-token")
                            .header("alg", "HS256")
                            .claim("sub", user.getEmail())
                            .build();
                });

        jwtService.generateToken(user);

        verify(jwtEncoder).encode(any(JwtEncoderParameters.class));
    }
}

