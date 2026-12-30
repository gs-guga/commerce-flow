package dev.commerceflow.inventory_service.messaging;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Component
public class InventoryDomainEventMessageValidator {

    private static final TypeReference<DomainEvent<JsonNode>> EVENT_TYPE =
            new TypeReference<>() {
            };

    private static final List<String> REQUIRED_ENVELOPE_FIELDS = List.of(
            "eventId",
            "eventType",
            "eventVersion",
            "occurredAt",
            "producer",
            "aggregateType",
            "aggregateId",
            "aggregateVersion",
            "correlationId",
            "causationId",
            "payload"
    );

    private static final Map<String, String> EXPECTED_STATUSES = Map.of(
            "inventory.reserved", "ACTIVE",
            "inventory.released", "RELEASED",
            "inventory.reservation.expired", "EXPIRED"
    );

    private final JsonMapper jsonMapper;

    public InventoryDomainEventMessageValidator(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public DomainEvent<JsonNode> validate(Message message) {

        if (message == null) {
            throw new PermanentEventProcessingException(
                    "RabbitMQ message must not be null"
            );
        }

        MessageProperties properties = message.getMessageProperties();

        if (properties.getDeliveryMode() != MessageDeliveryMode.PERSISTENT) {
            throw new PermanentEventProcessingException(
                    "Inventory events must use persistent delivery mode"
            );
        }

        String contentType = properties.getContentType();

        String normalizedContentType = contentType == null
                ? ""
                : contentType.toLowerCase(Locale.ROOT).trim();

        if (!normalizedContentType.equals("application/json")
                && !normalizedContentType.startsWith("application/json;")) {
            throw new PermanentEventProcessingException(
                    "Event content type must be application/json"
            );
        }

        JsonNode envelopeNode;

        try {
            envelopeNode = jsonMapper.readValue(
                    message.getBody(),
                    JsonNode.class
            );
        } catch (JacksonException exception) {
            throw new PermanentEventProcessingException(
                    "Event body is not valid JSON",
                    exception
            );
        }

        if (envelopeNode == null || !envelopeNode.isObject()) {
            throw new PermanentEventProcessingException(
                    "Event envelope must be a JSON object"
            );
        }

        for (String field : REQUIRED_ENVELOPE_FIELDS) {
            if (!envelopeNode.has(field)) {
                throw new PermanentEventProcessingException(
                        "Event envelope is missing required field: " + field
                );
            }
        }

        validateRawEnvelope(envelopeNode);

        DomainEvent<JsonNode> event;

        try {
            event = jsonMapper.convertValue(envelopeNode, EVENT_TYPE);
        } catch (JacksonException | IllegalArgumentException exception) {
            throw new PermanentEventProcessingException(
                    "Event envelope cannot be mapped to CommerceFlow v1",
                    exception
            );
        }

        validateEnvelope(event);
        validateAmqpMetadata(event, properties);
        validatePayload(event);

        return event;
    }

    private void validateRawEnvelope(JsonNode envelope) {

        requiredUuid(envelope, "eventId");
        requiredText(envelope, "eventType");

        JsonNode eventVersion = envelope.get("eventVersion");

        if (eventVersion == null
                || !eventVersion.isIntegralNumber()
                || !eventVersion.canConvertToInt()
                || eventVersion.asInt() != 1) {

            throw new PermanentEventProcessingException(
                    "eventVersion must be the integer 1"
            );
        }

        requiredInstant(envelope, "occurredAt");
        requiredText(envelope, "producer");
        requiredText(envelope, "aggregateType");
        requiredUuid(envelope, "aggregateId");

        JsonNode aggregateVersion = envelope.get("aggregateVersion");

        if (aggregateVersion == null
                || !aggregateVersion.isIntegralNumber()
                || !aggregateVersion.canConvertToLong()
                || aggregateVersion.asLong() < 0) {

            throw new PermanentEventProcessingException(
                    "aggregateVersion must be a non-negative integer"
            );
        }

        requiredUuid(envelope, "correlationId");

        JsonNode causationId = envelope.get("causationId");

        if (causationId != null && !causationId.isNull()) {
            parseUuid(causationId, "causationId");
        }

        JsonNode payload = envelope.get("payload");

        if (payload == null || !payload.isObject()) {
            throw new PermanentEventProcessingException(
                    "payload must be a JSON object"
            );
        }
    }

    private String requiredText(JsonNode node, String field) {

        JsonNode value = node.get(field);

        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw new PermanentEventProcessingException(
                    field + " must be a non-empty string"
            );
        }

        return value.asText();
    }

    private void validateEnvelope(DomainEvent<JsonNode> event) {

        if (event.eventId() == null
                || event.eventType() == null
                || event.eventVersion() != 1
                || event.occurredAt() == null
                || !"inventory-service".equals(event.producer())
                || !"InventoryReservation".equals(event.aggregateType())
                || event.aggregateId() == null
                || event.aggregateVersion() < 0
                || event.correlationId() == null
                || event.payload() == null
                || !event.payload().isObject()) {

            throw new PermanentEventProcessingException(
                    "Event envelope does not match the Inventory v1 contract"
            );
        }

        if (!EXPECTED_STATUSES.containsKey(event.eventType())) {
            throw new PermanentEventProcessingException(
                    "Unsupported Inventory event type: " + event.eventType()
            );
        }
    }

    private void validateAmqpMetadata(
            DomainEvent<JsonNode> event,
            MessageProperties properties
    ) {

        String expectedRoutingKey = event.eventType()
                + ".v"
                + event.eventVersion();

        if (!event.eventId().toString().equals(properties.getMessageId())) {
            throw new PermanentEventProcessingException(
                    "AMQP messageId does not match envelope eventId"
            );
        }

        if (!event.correlationId().toString()
                .equals(properties.getCorrelationId())) {

            throw new PermanentEventProcessingException(
                    "AMQP correlationId does not match envelope correlationId"
            );
        }

        if (!event.eventType().equals(properties.getType())) {
            throw new PermanentEventProcessingException(
                    "AMQP type does not match envelope eventType"
            );
        }

        if (!expectedRoutingKey.equals(properties.getReceivedRoutingKey())) {
            throw new PermanentEventProcessingException(
                    "AMQP routing key does not match event type and version"
            );
        }
    }

    private void validatePayload(DomainEvent<JsonNode> event) {

        JsonNode payload = event.payload();

        UUID reservationId = requiredUuid(payload, "reservationId");
        requiredUuid(payload, "productId");

        if (!event.aggregateId().equals(reservationId)) {
            throw new PermanentEventProcessingException(
                    "payload.reservationId must match aggregateId"
            );
        }

        if (!payload.has("orderId")) {
            throw new PermanentEventProcessingException(
                    "payload.orderId is required and may be null"
            );
        }

        JsonNode orderId = payload.get("orderId");

        if (!orderId.isNull()) {
            parseUuid(orderId, "orderId");
        }

        JsonNode quantity = payload.get("quantity");

        if (quantity == null
                || !quantity.isIntegralNumber()
                || !quantity.canConvertToLong()
                || quantity.asLong() < 1) {

            throw new PermanentEventProcessingException(
                    "payload.quantity must be a positive integer"
            );
        }

        String expectedStatus = EXPECTED_STATUSES.get(event.eventType());

        JsonNode status = payload.get("status");

        if (status == null
                || !status.isTextual()
                || !expectedStatus.equals(status.asText())) {

            throw new PermanentEventProcessingException(
                    "payload.status must be " + expectedStatus
                            + " for " + event.eventType()
            );
        }

        if ("inventory.released".equals(event.eventType())) {
            requiredInstant(payload, "releasedAt");
        } else {
            requiredInstant(payload, "expiresAt");
        }
    }

    private UUID requiredUuid(JsonNode node, String field) {

        JsonNode value = node.get(field);

        if (value == null || !value.isTextual()) {
            throw new PermanentEventProcessingException(
                    field + " must be a UUID string"
            );
        }

        return parseUuid(value, field);
    }

    private UUID parseUuid(JsonNode value, String field) {

        try {
            return UUID.fromString(value.asText());
        } catch (IllegalArgumentException exception) {
            throw new PermanentEventProcessingException(
                    field + " must be a valid UUID",
                    exception
            );
        }
    }

    private void requiredInstant(JsonNode node, String field) {

        JsonNode value = node.get(field);

        if (value == null || !value.isTextual()) {
            throw new PermanentEventProcessingException(
                    field + " must be an ISO-8601 timestamp"
            );
        }

        try {
            Instant.parse(value.asText());
        } catch (RuntimeException exception) {
            throw new PermanentEventProcessingException(
                    field + " must be a valid ISO-8601 timestamp",
                    exception
            );
        }
    }
}
