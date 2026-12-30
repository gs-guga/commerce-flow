package dev.commerceflow.inventory_service.messaging;

import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.stereotype.Component;

@Component
public class LoggingRejectAndDontRequeueRecoverer implements MessageRecoverer {

    private static final Logger log = LoggerFactory.getLogger(
            LoggingRejectAndDontRequeueRecoverer.class
    );

    private final MeterRegistry meterRegistry;

    private final RejectAndDontRequeueRecoverer delegate =
            new RejectAndDontRequeueRecoverer();

    public LoggingRejectAndDontRequeueRecoverer(
            MeterRegistry meterRegistry
    ) {
        this.meterRegistry = meterRegistry;
    }

    @Override
    public void recover(Message message, Throwable cause) {

        MessageProperties properties = message.getMessageProperties();

        meterRegistry.counter(
                "commerce.messaging.consumer.dead-letter.rejected",
                "consumer", "inventory-event-audit"
        ).increment();

        log.error(
                "Rejecting Inventory event without requeue; broker will route it to the configured DLX. messageId={}, eventType={}, correlationId={}, routingKey={}, causeType={}, causeMessage={}",
                properties.getMessageId(),
                properties.getType(),
                properties.getCorrelationId(),
                properties.getReceivedRoutingKey(),
                cause.getClass().getSimpleName(),
                cause.getMessage()
        );

        delegate.recover(message, cause);
    }
}
