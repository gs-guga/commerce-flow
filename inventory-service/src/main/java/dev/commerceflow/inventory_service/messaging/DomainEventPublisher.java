package dev.commerceflow.inventory_service.messaging;

public interface DomainEventPublisher {

    void publish(DomainEvent<?> event);
}
