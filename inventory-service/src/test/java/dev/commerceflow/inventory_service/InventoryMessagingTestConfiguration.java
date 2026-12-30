package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.messaging.DomainEventPublisher;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
class InventoryMessagingTestConfiguration {

    @Bean
    @Primary
    DomainEventPublisher testDomainEventPublisher() {
        return event -> {
            // Publisher simulado nos testes gerais de integração.
        };
    }
}