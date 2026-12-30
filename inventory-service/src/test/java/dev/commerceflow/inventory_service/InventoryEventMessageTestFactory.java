package dev.commerceflow.inventory_service;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;

import java.time.Instant;
import java.util.UUID;

final class InventoryEventMessageTestFactory {

    private static final JsonMapper OBJECT_MAPPER =
            JsonMapper.builder().findAndAddModules().build();

    private InventoryEventMessageTestFactory() {
    }

    static Message createMessage(
            String eventType,
            String status,
            long quantity
    ) {
        try {
            UUID eventId = UUID.randomUUID();
            UUID correlationId = UUID.randomUUID();
            UUID reservationId = UUID.randomUUID();
            UUID productId = UUID.randomUUID();

            ObjectNode envelope = OBJECT_MAPPER.createObjectNode();

            envelope.put("eventId", eventId.toString());
            envelope.put("eventType", eventType);
            envelope.put("eventVersion", 1);
            envelope.put("occurredAt", Instant.now().toString());
            envelope.put("producer", "inventory-service");
            envelope.put("aggregateType", "InventoryReservation");
            envelope.put("aggregateId", reservationId.toString());
            envelope.put("aggregateVersion", 0);
            envelope.put("correlationId", correlationId.toString());
            envelope.putNull("causationId");

            ObjectNode payload = envelope.putObject("payload");

            payload.put("reservationId", reservationId.toString());
            payload.putNull("orderId");
            payload.put("productId", productId.toString());
            payload.put("quantity", quantity);
            payload.put("status", status);

            if ("inventory.released".equals(eventType)) {
                payload.put("releasedAt", Instant.now().toString());
            } else {
                payload.put(
                        "expiresAt",
                        Instant.now().plusSeconds(300).toString()
                );
            }

            MessageProperties properties = new MessageProperties();

            properties.setContentType("application/json");
            properties.setMessageId(eventId.toString());
            properties.setCorrelationId(correlationId.toString());
            properties.setType(eventType);
            properties.setReceivedRoutingKey(eventType + ".v1");
            properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);

            return new Message(
                    OBJECT_MAPPER.writeValueAsBytes(envelope),
                    properties
            );

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Could not build test event message",
                    exception
            );
        }
    }
}