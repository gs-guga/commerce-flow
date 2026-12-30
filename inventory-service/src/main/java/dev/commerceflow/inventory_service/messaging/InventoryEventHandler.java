package dev.commerceflow.inventory_service.messaging;

import tools.jackson.databind.JsonNode;

public interface InventoryEventHandler {

    void handle(DomainEvent<JsonNode> event);
}