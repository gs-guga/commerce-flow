package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.config.RabbitConsumerRetryConfiguration;

import dev.commerceflow.inventory_service.messaging.InventoryDomainEventConsumer;
import dev.commerceflow.inventory_service.messaging.InventoryDomainEventMessageValidator;
import dev.commerceflow.inventory_service.messaging.InventoryEventHandler;
import dev.commerceflow.inventory_service.messaging.LoggingRejectAndDontRequeueRecoverer;
import dev.commerceflow.inventory_service.messaging.PermanentEventProcessingException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.amqp.listener.ListenerExecutionFailedException;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;

import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class InventoryDomainEventConsumerTests {

    private InventoryEventHandler eventHandler;
    private SimpleMeterRegistry meterRegistry;
    private InventoryDomainEventConsumer consumer;
    private LoggingRejectAndDontRequeueRecoverer recoverer;

    private final JsonMapper jsonMapper =
            JsonMapper.builder().findAndAddModules().build();

    @BeforeEach
    void setUp() {

        eventHandler = mock(InventoryEventHandler.class);

        meterRegistry = new SimpleMeterRegistry();

        recoverer = new LoggingRejectAndDontRequeueRecoverer(
                meterRegistry
        );

        InventoryDomainEventMessageValidator validator =
                new InventoryDomainEventMessageValidator(jsonMapper);

        RetryPolicy retryPolicy =
                RabbitConsumerRetryConfiguration.createRetryPolicy(
                        3,
                        Duration.ofMillis(1),
                        6.0,
                        Duration.ofMinutes(2)
                );

        RetryTemplate retryTemplate = new RetryTemplate(retryPolicy);

        consumer = new InventoryDomainEventConsumer(
                validator,
                eventHandler,
                retryTemplate,
                recoverer,
                meterRegistry
        );
    }

    @Test
    void shouldPassValidatedEventsToTheHandlerAndCountSuccess() {

        Message message = createMessage(
                "inventory.reserved",
                "ACTIVE",
                2
        );

        consumer.consume(message);

        verify(eventHandler).handle(any());

        assertEquals(
                1.0,
                meterRegistry.get(
                                "commerce.messaging.consumer.messages"
                        )
                        .tag("consumer", "inventory-event-audit")
                        .tag("result", "success")
                        .counter()
                        .count()
        );
    }

    @Test
    void shouldRetryTransientHandlerFailuresAndSendExhaustedMessageToDlq() {

        Message message = createMessage(
                "inventory.reserved",
                "ACTIVE",
                2
        );

        doThrow(new IllegalStateException("temporary handler failure"))
                .when(eventHandler)
                .handle(any());

        assertRejectedWithoutRequeue(
                () -> consumer.consume(message)
        );

        verify(eventHandler, times(4)).handle(any());

        assertEquals(
                4.0,
                meterRegistry.get(
                                "commerce.messaging.consumer.attempt.failures"
                        )
                        .tag("consumer", "inventory-event-audit")
                        .counter()
                        .count()
        );

        assertEquals(
                1.0,
                meterRegistry.get(
                                "commerce.messaging.consumer.dead-letter.rejected"
                        )
                        .tag("consumer", "inventory-event-audit")
                        .counter()
                        .count()
        );
    }

    @Test
    void shouldSendInvalidContractDirectlyToDlqWithoutRetry() {

        Message message = createMessage(
                "inventory.reserved",
                "ACTIVE",
                -1
        );

        assertRejectedWithoutRequeue(
                () -> consumer.consume(message)
        );

        verify(eventHandler, never()).handle(any());

        assertEquals(
                1.0,
                meterRegistry.get(
                                "commerce.messaging.consumer.attempt.failures"
                        )
                        .tag("consumer", "inventory-event-audit")
                        .counter()
                        .count()
        );

        assertEquals(
                1.0,
                meterRegistry.get(
                                "commerce.messaging.consumer.dead-letter.rejected"
                        )
                        .tag("consumer", "inventory-event-audit")
                        .counter()
                        .count()
        );
    }

    private void assertRejectedWithoutRequeue(
            org.junit.jupiter.api.function.Executable action
    ) {

        ListenerExecutionFailedException exception = assertThrows(
                ListenerExecutionFailedException.class,
                action
        );

        assertInstanceOf(
                AmqpRejectAndDontRequeueException.class,
                exception.getCause()
        );
    }

    private Message createMessage(
            String eventType,
            String status,
            long quantity
    ) {

        try {
            UUID eventId = UUID.randomUUID();
            UUID correlationId = UUID.randomUUID();
            UUID reservationId = UUID.randomUUID();
            UUID productId = UUID.randomUUID();

            ObjectNode envelope = jsonMapper.createObjectNode();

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
                payload.put(
                        "releasedAt",
                        Instant.now().toString()
                );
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
                    jsonMapper.writeValueAsBytes(envelope),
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