package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.messaging.DomainEvent;
import dev.commerceflow.inventory_service.messaging.InventoryDomainEventMessageValidator;
import dev.commerceflow.inventory_service.messaging.PermanentEventProcessingException;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InventoryDomainEventMessageValidatorTests {

    private InventoryDomainEventMessageValidator validator;

    @BeforeEach
    void setUp() {
        validator = new InventoryDomainEventMessageValidator(
                JsonMapper.builder().findAndAddModules().build()
        );
    }

    @Test
    void shouldAcceptAValidReservedEvent() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "inventory.reserved",
                "ACTIVE",
                3
        );

        DomainEvent<?> event = validator.validate(message);

        assertEquals("inventory.reserved", event.eventType());
        assertEquals(1, event.eventVersion());
    }

    @Test
    void shouldAcceptAllThreeInventoryV1EventContracts() {
        Message released = InventoryEventMessageTestFactory.createMessage(
                "inventory.released",
                "RELEASED",
                3
        );

        Message expired = InventoryEventMessageTestFactory.createMessage(
                "inventory.reservation.expired",
                "EXPIRED",
                3
        );

        assertEquals(
                "inventory.released",
                validator.validate(released).eventType()
        );

        assertEquals(
                "inventory.reservation.expired",
                validator.validate(expired).eventType()
        );
    }

    @Test
    void shouldRejectNonPersistentMessages() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "inventory.reserved",
                "ACTIVE",
                3
        );

        message.getMessageProperties().setDeliveryMode(
                MessageDeliveryMode.NON_PERSISTENT
        );

        assertThrows(
                PermanentEventProcessingException.class,
                () -> validator.validate(message)
        );
    }

    @Test
    void shouldRejectStringInsteadOfIntegerEventVersion() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "inventory.reserved",
                "ACTIVE",
                3
        );

        String body = new String(
                message.getBody(),
                java.nio.charset.StandardCharsets.UTF_8
        ).replace(
                "\"eventVersion\":1",
                "\"eventVersion\":\"1\""
        );

        Message invalid = new Message(
                body.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                message.getMessageProperties()
        );

        assertThrows(
                PermanentEventProcessingException.class,
                () -> validator.validate(invalid)
        );
    }

    @Test
    void shouldRejectUnsupportedContentTypes() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "inventory.reserved",
                "ACTIVE",
                3
        );

        message.getMessageProperties().setContentType("text/plain");

        assertThrows(
                PermanentEventProcessingException.class,
                () -> validator.validate(message)
        );
    }

    @Test
    void shouldRejectEnvelopeWithoutExplicitNullableCausationIdField() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "inventory.reserved",
                "ACTIVE",
                3
        );

        String body = new String(
                message.getBody(),
                java.nio.charset.StandardCharsets.UTF_8
        ).replace("\"causationId\":null,", "");

        Message invalid = new Message(
                body.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                message.getMessageProperties()
        );

        assertThrows(
                PermanentEventProcessingException.class,
                () -> validator.validate(invalid)
        );
    }

    @Test
    void shouldRejectIncorrectRoutingKey() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "inventory.reserved",
                "ACTIVE",
                3
        );

        message.getMessageProperties().setReceivedRoutingKey(
                "inventory.released.v1"
        );

        assertThrows(
                PermanentEventProcessingException.class,
                () -> validator.validate(message)
        );
    }

    @Test
    void shouldRejectUnsupportedEventTypes() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "order.created",
                "ACTIVE",
                3
        );

        assertThrows(
                PermanentEventProcessingException.class,
                () -> validator.validate(message)
        );
    }

    @Test
    void shouldRejectAmqpMessageIdThatDoesNotMatchTheEnvelope() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "inventory.reserved",
                "ACTIVE",
                3
        );

        message.getMessageProperties().setMessageId(
                UUID.randomUUID().toString()
        );

        assertThrows(
                PermanentEventProcessingException.class,
                () -> validator.validate(message)
        );
    }

    @Test
    void shouldRejectNonPositiveQuantities() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "inventory.reserved",
                "ACTIVE",
                0
        );

        assertThrows(
                PermanentEventProcessingException.class,
                () -> validator.validate(message)
        );
    }

    @Test
    void shouldRejectAnIncorrectStatusForTheEventType() {
        Message message = InventoryEventMessageTestFactory.createMessage(
                "inventory.reserved",
                "RELEASED",
                3
        );

        assertThrows(
                PermanentEventProcessingException.class,
                () -> validator.validate(message)
        );
    }
}