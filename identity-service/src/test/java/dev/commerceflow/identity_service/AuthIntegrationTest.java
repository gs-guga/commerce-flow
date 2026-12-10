
package dev.commerceflow.identity_service;


import dev.commerceflow.identity_service.entity.Role;
import dev.commerceflow.identity_service.entity.User;
import dev.commerceflow.identity_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    private final String email = "integration@commerceflow.com";
    private final String password = "Integration123";

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setName("Integration Test");
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(Role.CUSTOMER);
        user.setActive(true);

        userRepository.save(user);
    }

    @Test
    void shouldAuthenticateButCannotAccessAdminEndpoint() throws Exception {

        String loginRequest = """
                {
                    "email": "integration@commerceflow.com",
                    "password": "Integration123"
                }
                """;

        String loginResponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode response = objectMapper.readTree(loginResponse);

        String token = response.get("accessToken").asText();

        org.junit.jupiter.api.Assertions.assertNotNull(token,
                "Login response should contain a JWT");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectProtectedEndpointWithoutToken() throws Exception {

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldConvertCustomerRoleToAuthority() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("sub", email)
                .claim("role", "CUSTOMER")
                .build();

        JwtAuthenticationToken authentication =
                (JwtAuthenticationToken) jwtAuthenticationConverter.convert(jwt);

        org.junit.jupiter.api.Assertions.assertTrue(
                authentication.getAuthorities().contains(
                        new SimpleGrantedAuthority("ROLE_CUSTOMER")
                )
        );
    }
    @Test
    void shouldConvertAdminRoleToAuthority() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("sub", email)
                .claim("role", "ADMIN")
                .build();

        JwtAuthenticationToken authentication =
                (JwtAuthenticationToken) jwtAuthenticationConverter.convert(jwt);

        org.junit.jupiter.api.Assertions.assertTrue(
                authentication.getAuthorities().contains(
                        new SimpleGrantedAuthority("ROLE_ADMIN")
                )
        );
    }
}

