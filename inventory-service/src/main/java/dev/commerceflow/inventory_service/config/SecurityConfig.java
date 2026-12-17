package dev.commerceflow.inventory_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        return http
                .csrf(AbstractHttpConfigurer::disable)

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                .authorizeHttpRequests(auth -> auth

                        // Public documentation and health endpoint
                        .requestMatchers(
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html"
                        ).permitAll()

                        .requestMatchers(
                                HttpMethod.GET,
                                "/actuator/health",
                                "/actuator/health/**"
                        ).permitAll()

                        // Movement history: ADMIN only
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/inventory/*/movements"
                        ).hasRole("ADMIN")

                        // Inventory reading: CUSTOMER and ADMIN
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/inventory",
                                "/api/inventory/*"
                        ).hasAnyRole("CUSTOMER", "ADMIN")

                        // Reservations: CUSTOMER and ADMIN
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/inventory/*/reservations"
                        ).hasAnyRole("CUSTOMER", "ADMIN")

                        // Releasing reservations: ADMIN only
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/inventory/reservations/*/release"
                        ).hasRole("ADMIN")

                        // Stock creation and movements: ADMIN only
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/inventory",
                                "/api/inventory/*/movements"
                        ).hasRole("ADMIN")

                        .anyRequest().authenticated()
                )

                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(
                                        jwtAuthenticationConverter()
                                )
                        )
                )

                .build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        authoritiesConverter.setAuthoritiesClaimName("role");
        authoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);

        return converter;
    }
}