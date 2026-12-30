package dev.commerceflow.inventory_service.messaging;

import io.micrometer.core.instrument.MeterRegistry;
import tools.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        prefix = "commerce.messaging.consumer",
        name = "enabled",
        havingValue = "true"
)
public class InventoryDomainEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(
            InventoryDomainEventConsumer.class
    );

    private static final String CONSUMER_NAME = "inventory-event-audit";

    private final InventoryDomainEventMessageValidator validator;
    private final InventoryEventHandler eventHandler;
    private final RetryTemplate retryTemplate;
    private final LoggingRejectAndDontRequeueRecoverer recoverer;
    private final MeterRegistry meterRegistry;

    public InventoryDomainEventConsumer(
            InventoryDomainEventMessageValidator validator,
            InventoryEventHandler eventHandler,
            RetryTemplate retryTemplate,
            LoggingRejectAndDontRequeueRecoverer recoverer,
            MeterRegistry meterRegistry
    ) {
        this.validator = validator;
        this.eventHandler = eventHandler;
        this.retryTemplate = retryTemplate;
        this.recoverer = recoverer;
        this.meterRegistry = meterRegistry;
    }

    @RabbitListener(queues = "${commerce.messaging.consumer.inventory-queue}")
    public void consume(Message message) {

        try {
            retryTemplate.execute(() -> {

                try {
                    DomainEvent<JsonNode> event = validator.validate(message);
                    eventHandler.handle(event);

                    return null;

                } catch (RuntimeException exception) {

                    meterRegistry.counter(
                            "commerce.messaging.consumer.attempt.failures",
                            "consumer", CONSUMER_NAME
                    ).increment();

                    log.warn(
                            "Inventory event processing attempt failed. messageId={}, eventType={}, correlationId={}, exceptionType={}",
                            message.getMessageProperties().getMessageId(),
                            message.getMessageProperties().getType(),
                            message.getMessageProperties().getCorrelationId(),
                            exception.getClass().getSimpleName()
                    );

                    throw exception;
                }
            });

            meterRegistry.counter(
                    "commerce.messaging.consumer.messages",
                    "consumer", CONSUMER_NAME,
                    "result", "success"
            ).increment();

        } catch (RetryException exception) {

            meterRegistry.counter(
                    "commerce.messaging.consumer.messages",
                    "consumer", CONSUMER_NAME,
                    "result", "failure"
            ).increment();

            Throwable cause = exception.getCause() != null
                    ? exception.getCause()
                    : exception;

            log.error(
                    "Inventory event processing stopped. messageId={}, eventType={}, correlationId={}, retries={}",
                    message.getMessageProperties().getMessageId(),
                    message.getMessageProperties().getType(),
                    message.getMessageProperties().getCorrelationId(),
                    exception.getRetryCount(),
                    exception
            );

            recoverer.recover(message, cause);

        } catch (RuntimeException exception) {

            meterRegistry.counter(
                    "commerce.messaging.consumer.messages",
                    "consumer", CONSUMER_NAME,
                    "result", "failure"
            ).increment();

            recoverer.recover(message, exception);
        }
    }
}