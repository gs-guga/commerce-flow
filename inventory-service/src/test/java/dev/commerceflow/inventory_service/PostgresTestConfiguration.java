package dev.commerceflow.inventory_service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

@TestConfiguration(proxyBeanMethods = false)
class PostgresTestConfiguration {

    @Bean
    @ServiceConnection
    @ConditionalOnProperty(
            name = "inventory.testcontainers.enabled",
            havingValue = "true",
            matchIfMissing = true
    )
    PostgreSQLContainer inventoryPostgresContainer() {
        return new PostgreSQLContainer("postgres:17")
                .withDatabaseName("commerce_inventory_test")
                .withUsername("inventory_test")
                .withPassword("inventory_test");
    }
}
