
package dev.commerceflow.identity_service.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class JwtDecoderTest {

    private JwtDecoder jwtDecoder;
    private JwtEncoder jwtEncoder;

    @BeforeEach
    void setUp() {
        byte[] keyBytes = new byte[32];
        java.util.Arrays.fill(keyBytes, (byte) 1);

        SecretKey secretKey = new SecretKeySpec(keyBytes, "HmacSHA256");

        JwtConfig jwtConfig = new JwtConfig();

        jwtDecoder = jwtConfig.jwtDecoder(secretKey);
        jwtEncoder = jwtConfig.jwtEncoder(secretKey);
    }

    @Test
    void shouldRejectMalformedToken() {
        assertThrows(JwtException.class,
                () -> jwtDecoder.decode("token-malformado"));
    }

    @Test
    void shouldRejectTokenWithInvalidSignature() {
        String token = createToken(
                Instant.now(),
                Instant.now().plusSeconds(900)
        );

        String invalidToken = token.substring(0, token.lastIndexOf('.') + 1)
                + "assinatura-invalida";

        assertThrows(JwtException.class,
                () -> jwtDecoder.decode(invalidToken));
    }

    @Test
    void shouldRejectExpiredToken() {
        String token = createToken(
                Instant.now().minusSeconds(120),
                Instant.now().minusSeconds(60)
        );

        assertThrows(JwtException.class,
                () -> jwtDecoder.decode(token));
    }

    private String createToken(Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("commerce-flow-identity")
                .subject("usuario@commerceflow.com")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return jwtEncoder.encode(
                org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(
                        header, claims
                )
        ).getTokenValue();
    }
}
