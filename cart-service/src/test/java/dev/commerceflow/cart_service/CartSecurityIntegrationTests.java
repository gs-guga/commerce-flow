package dev.commerceflow.cart_service;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.enums.CartStatus;
import dev.commerceflow.cart_service.repository.CartRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@CartIntegrationTest
@AutoConfigureMockMvc
@Transactional
class CartSecurityIntegrationTests {

    private static final String TEST_SECRET =
            "dGVzdC1jb21tZXJjZWZsb3ctaW52ZW50b3J5LWp3dC1zZWNyZXQta2V5LTIwMjY=";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CartRepository cartRepository;

    @Test
    void shouldAllowCustomerWithValidJwt() throws Exception {

        UUID userId = UUID.randomUUID();

        String token = createSignedToken(userId, "CUSTOMER", TEST_SECRET);

        mockMvc.perform(post("/api/cart")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId")
                        .value(userId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertTrue(
                cartRepository.findByUserIdAndStatus(
                        userId,
                        CartStatus.ACTIVE
                ).isPresent()
        );
    }

    @Test
    void shouldAllowAdminWithValidJwt() throws Exception {

        UUID userId = UUID.randomUUID();

        String token = createSignedToken(userId, "ADMIN", TEST_SECRET);

        mockMvc.perform(post("/api/cart")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId")
                        .value(userId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void shouldRejectUnsupportedRole() throws Exception {

        UUID userId = UUID.randomUUID();

        String token = createSignedToken(
                userId,
                "SUPPORT",
                TEST_SECRET
        );

        mockMvc.perform(post("/api/cart")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isForbidden());

        assertTrue(
                cartRepository.findByUserIdAndStatus(
                        userId,
                        CartStatus.ACTIVE
                ).isEmpty()
        );
    }

    @Test
    void shouldRejectJwtWithInvalidSignature() throws Exception {

        UUID userId = UUID.randomUUID();

        String differentSecret = Base64.getEncoder().encodeToString(
                "another-secret-that-is-at-least-32-bytes".getBytes(
                        StandardCharsets.UTF_8
                )
        );

        String token = createSignedToken(
                userId,
                "CUSTOMER",
                differentSecret
        );

        mockMvc.perform(post("/api/cart")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isUnauthorized());

        assertTrue(
                cartRepository.findByUserIdAndStatus(
                        userId,
                        CartStatus.ACTIVE
                ).isEmpty()
        );
    }

    @Test
    void shouldRejectRequestWithoutBearerToken() throws Exception {

        mockMvc.perform(get("/api/cart/active"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldPreventAdminFromAccessingAnotherUsersCart()
            throws Exception {

        UUID ownerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        cartRepository.saveAndFlush(new Cart(ownerId));

        String token = createSignedToken(
                adminId,
                "ADMIN",
                TEST_SECRET
        );

        mockMvc.perform(get("/api/cart/active")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isNotFound());

        assertTrue(
                cartRepository.findByUserIdAndStatus(
                        ownerId,
                        CartStatus.ACTIVE
                ).isPresent()
        );

        assertTrue(
                cartRepository.findByUserIdAndStatus(
                        adminId,
                        CartStatus.ACTIVE
                ).isEmpty()
        );
    }

    private String createSignedToken(
            UUID userId,
            String role,
            String base64Secret
    ) {

        byte[] keyBytes = Base64.getDecoder().decode(base64Secret);

        SecretKey secretKey = new SecretKeySpec(
                keyBytes,
                "HmacSHA256"
        );

        NimbusJwtEncoder encoder = new NimbusJwtEncoder(
                new ImmutableSecret<>(secretKey)
        );

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("http://commerce-flow-identity")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .subject("security.test@commerceflow.com")
                .claim("userId", userId.toString())
                .claim("role", role)
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return encoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}