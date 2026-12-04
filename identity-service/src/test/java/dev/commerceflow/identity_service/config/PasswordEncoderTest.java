package dev.commerceflow.identity_service.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class PasswordEncoderTest {

    private final PasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    @Test
    void shouldEncodePasswordUsingBCrypt() {

        String rawPassword = "SenhaSegura123";
        String encodedPassword = passwordEncoder.encode(rawPassword);

        assertNotEquals(rawPassword, encodedPassword);
        assertTrue(encodedPassword.startsWith("$2"));
    }

    @Test
    void shouldMatchRawPasswordWithEncodedPassword() {

        String rawPassword = "SenhaSegura123";
        String encodedPassword = passwordEncoder.encode(rawPassword);

        assertTrue(passwordEncoder.matches(rawPassword, encodedPassword));
    }

    @Test
    void shouldNotMatchIncorrectPassword() {

        String encodedPassword =
                passwordEncoder.encode("SenhaSegura123");

        assertFalse(passwordEncoder.matches(
                "SenhaErrada123",
                encodedPassword
        ));
    }

    @Test
    void shouldGenerateDifferentHashesForSamePassword() {

        String rawPassword = "SenhaSegura123";

        String firstHash = passwordEncoder.encode(rawPassword);
        String secondHash = passwordEncoder.encode(rawPassword);

        assertNotEquals(firstHash, secondHash);

        assertTrue(passwordEncoder.matches(rawPassword, firstHash));
        assertTrue(passwordEncoder.matches(rawPassword, secondHash));
    }
}