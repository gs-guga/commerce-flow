package dev.commerceflow.cart_service;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

@TestConfiguration(proxyBeanMethods = false)
class PostgresTestConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer cartPostgresContainer() {
        return new PostgreSQLContainer("postgres:17")
                .withDatabaseName("commerce_cart_test")
                .withUsername("cart_test")
                .withPassword("cart_test");
    }
}