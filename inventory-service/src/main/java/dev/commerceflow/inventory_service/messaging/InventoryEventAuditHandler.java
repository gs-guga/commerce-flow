package dev.commerceflow.inventory_service.messaging;

import tools.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventAuditHandler implements InventoryEventHandler {

    private static final Logger log = LoggerFactory.getLogger(
            InventoryEventAuditHandler.class
    );

    @Override
    public void handle(DomainEvent<JsonNode> event) {

        log.info(
                "Inventory event accepted by technical audit consumer. eventId={}, eventType={}, aggregateId={}, aggregateVersion={}, correlationId={}",
                event.eventId(),
                event.eventType(),
                event.aggregateId(),
                event.aggregateVersion(),
                event.correlationId()
        );
    }
}