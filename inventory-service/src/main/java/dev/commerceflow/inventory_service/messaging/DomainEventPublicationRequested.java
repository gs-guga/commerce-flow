package dev.commerceflow.inventory_service.messaging;

public record DomainEventPublicationRequested(
        DomainEvent<?> event
) {
}