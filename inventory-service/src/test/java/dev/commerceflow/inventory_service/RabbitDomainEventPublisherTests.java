package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.messaging.DomainEvent;
import dev.commerceflow.inventory_service.messaging.EventPublicationException;
import dev.commerceflow.inventory_service.messaging.RabbitDomainEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RabbitDomainEventPublisherTests {

    private RabbitTemplate rabbitTemplate;

    private RabbitDomainEventPublisher publisher;

    @BeforeEach
    void setUp() {
        rabbitTemplate = mock(RabbitTemplate.class);

        publisher = new RabbitDomainEventPublisher(
                rabbitTemplate,
                "commerce.events",
                Duration.ofSeconds(1)
        );
    }

    @Test
    void shouldPublishPersistentJsonEventAndReceiveAck() {

        DomainEvent<String> event = createEvent();

        doAnswer(invocation -> {

            CorrelationData correlationData = invocation.getArgument(4);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(true, null)
            );

            return null;

        }).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(),
                any(MessagePostProcessor.class),
                any(CorrelationData.class)
        );

        publisher.publish(event);

        var processorCaptor =
                org.mockito.ArgumentCaptor.forClass(
                        MessagePostProcessor.class
                );

        verify(rabbitTemplate).convertAndSend(
                eq("commerce.events"),
                eq("inventory.reserved.v1"),
                eq(event),
                processorCaptor.capture(),
                any(CorrelationData.class)
        );

        Message message = processorCaptor.getValue()
                .postProcessMessage(
                        new Message(
                                new byte[0],
                                new MessageProperties()
                        )
                );

        MessageProperties properties = message.getMessageProperties();

        assertEquals(
                event.eventId().toString(),
                properties.getMessageId()
        );

        assertEquals(
                event.correlationId().toString(),
                properties.getCorrelationId()
        );

        assertEquals(
                "inventory.reserved",
                properties.getType()
        );

        assertEquals(
                "application/json",
                properties.getContentType()
        );

        assertEquals(
                MessageDeliveryMode.PERSISTENT,
                properties.getDeliveryMode()
        );
    }

    @Test
    void shouldThrowWhenRabbitMqReturnsNegativeConfirmation() {

        DomainEvent<String> event = createEvent();

        doAnswer(invocation -> {

            CorrelationData correlationData = invocation.getArgument(4);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(false, "Test NACK")
            );

            return null;

        }).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(),
                any(MessagePostProcessor.class),
                any(CorrelationData.class)
        );

        assertThrows(
                EventPublicationException.class,
                () -> publisher.publish(event)
        );
    }

    @Test
    void shouldThrowWhenPublisherConfirmTimesOut() {

        RabbitDomainEventPublisher publisherWithShortTimeout =
                new RabbitDomainEventPublisher(
                        rabbitTemplate,
                        "commerce.events",
                        Duration.ofMillis(10)
                );

        assertThrows(
                EventPublicationException.class,
                () -> publisherWithShortTimeout.publish(createEvent())
        );
    }

    private DomainEvent<String> createEvent() {

        return new DomainEvent<>(
                UUID.randomUUID(),
                "inventory.reserved",
                1,
                Instant.now(),
                "inventory-service",
                "InventoryReservation",
                UUID.randomUUID(),
                0,
                UUID.randomUUID(),
                null,
                "test-payload"
        );
    }
}