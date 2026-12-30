package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.messaging.LoggingRejectAndDontRequeueRecoverer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.listener.ListenerExecutionFailedException;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoggingRejectAndDontRequeueRecovererTests {

    @Test
    void shouldRejectExhaustedMessageWithoutRequeueAndRecordDeadLetterMetric() {

        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

        LoggingRejectAndDontRequeueRecoverer recoverer =
                new LoggingRejectAndDontRequeueRecoverer(meterRegistry);

        MessageProperties properties = new MessageProperties();

        properties.setMessageId("test-event-001");
        properties.setType("inventory.reserved");
        properties.setCorrelationId("test-correlation-001");
        properties.setContentType("application/json");
        properties.setReceivedRoutingKey("inventory.reserved.v1");
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);

        Message message = new Message(
                "{}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                properties
        );

        ListenerExecutionFailedException exception = assertThrows(
                ListenerExecutionFailedException.class,
                () -> recoverer.recover(
                        message,
                        new IllegalStateException(
                                "temporary failure exhausted retries"
                        )
                )
        );

        assertInstanceOf(
                AmqpRejectAndDontRequeueException.class,
                exception.getCause()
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
}