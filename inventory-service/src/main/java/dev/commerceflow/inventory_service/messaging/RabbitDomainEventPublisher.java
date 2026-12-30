package dev.commerceflow.inventory_service.messaging;

import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class RabbitDomainEventPublisher implements DomainEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final Duration confirmTimeout;

    public RabbitDomainEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${commerce.messaging.exchange}") String exchange,
            @Value("${commerce.messaging.publisher-confirm-timeout:5s}")
            Duration confirmTimeout
    ) {

        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.confirmTimeout = confirmTimeout;
    }

    @Override
    public void publish(DomainEvent<?> event) {

        String routingKey = event.eventType()
                + ".v"
                + event.eventVersion();

        CorrelationData correlationData = new CorrelationData(
                event.eventId().toString()
        );

        rabbitTemplate.convertAndSend(
                exchange,
                routingKey,
                event,
                message -> {

                    var properties = message.getMessageProperties();

                    properties.setMessageId(event.eventId().toString());
                    properties.setCorrelationId(
                            event.correlationId().toString()
                    );
                    properties.setType(event.eventType());
                    properties.setDeliveryMode(
                            MessageDeliveryMode.PERSISTENT
                    );
                    properties.setContentType("application/json");

                    return message;
                },
                correlationData
        );

        awaitConfirmation(event, correlationData);
    }

    private void awaitConfirmation(
            DomainEvent<?> event,
            CorrelationData correlationData
    ) {

        try {

            CorrelationData.Confirm confirm = correlationData
                    .getFuture()
                    .get(
                            confirmTimeout.toMillis(),
                            TimeUnit.MILLISECONDS
                    );

            var returnedMessage = correlationData.getReturned();

            if (returnedMessage != null) {

                throw new EventPublicationException(
                        "RabbitMQ returned event "
                                + event.eventId()
                                + ": "
                                + returnedMessage.getReplyCode()
                                + " - "
                                + returnedMessage.getReplyText()
                );
            }

            if (!confirm.ack()) {

                throw new EventPublicationException(
                        "RabbitMQ negatively acknowledged event "
                                + event.eventId()
                                + ". Reason: "
                                + confirm.reason()
                );
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new EventPublicationException(
                    "Interrupted while waiting for RabbitMQ confirmation",
                    exception
            );

        } catch (ExecutionException | TimeoutException exception) {

            throw new EventPublicationException(
                    "Could not confirm publication of event "
                            + event.eventId(),
                    exception
            );
        }
    }
}
