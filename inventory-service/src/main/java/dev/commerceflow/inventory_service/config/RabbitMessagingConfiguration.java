package dev.commerceflow.inventory_service.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;

import java.util.Map;

@Configuration(proxyBeanMethods = false)
@EnableRabbit
public class RabbitMessagingConfiguration {

    private static final int QUEUE_MAX_LENGTH = 100_000;

    @Bean
    public JacksonJsonMessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public TopicExchange commerceEventsExchange(
            @Value("${commerce.messaging.exchange}") String exchangeName
    ) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public TopicExchange commerceEventsDeadLetterExchange(
            @Value("${commerce.messaging.dead-letter.exchange}") String exchangeName
    ) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue inventoryDomainEventsQueue(
            @Value("${commerce.messaging.consumer.inventory-queue}") String queueName,
            @Value("${commerce.messaging.dead-letter.exchange}") String deadLetterExchange,
            @Value("${commerce.messaging.dead-letter.inventory-routing-key}") String deadLetterRoutingKey
    ) {
        return new Queue(
                queueName,
                true,
                false,
                false,
                Map.of(
                        "x-queue-type", "quorum",
                        "x-max-length", QUEUE_MAX_LENGTH,
                        "x-overflow", "reject-publish",
                        "x-dead-letter-exchange", deadLetterExchange,
                        "x-dead-letter-routing-key", deadLetterRoutingKey,
                        "x-dead-letter-strategy", "at-least-once"
                )
        );
    }

    @Bean
    public Queue inventoryDomainEventsDeadLetterQueue(
            @Value("${commerce.messaging.consumer.inventory-dlq-queue}") String queueName
    ) {
        return new Queue(
                queueName,
                true,
                false,
                false,
                Map.of(
                        "x-queue-type", "quorum",
                        "x-max-length", QUEUE_MAX_LENGTH,
                        "x-overflow", "reject-publish"
                )
        );
    }

    @Bean
    public Binding inventoryReservedBinding(
            @Qualifier("inventoryDomainEventsQueue") Queue queue,
            @Qualifier("commerceEventsExchange") TopicExchange exchange
    ) {
        return BindingBuilder.bind(queue)
                .to(exchange)
                .with("inventory.reserved.v1");
    }

    @Bean
    public Binding inventoryReleasedBinding(
            @Qualifier("inventoryDomainEventsQueue") Queue queue,
            @Qualifier("commerceEventsExchange") TopicExchange exchange
    ) {
        return BindingBuilder.bind(queue)
                .to(exchange)
                .with("inventory.released.v1");
    }

    @Bean
    public Binding inventoryReservationExpiredBinding(
            @Qualifier("inventoryDomainEventsQueue") Queue queue,
            @Qualifier("commerceEventsExchange") TopicExchange exchange
    ) {
        return BindingBuilder.bind(queue)
                .to(exchange)
                .with("inventory.reservation.expired.v1");
    }

    @Bean
    public Binding inventoryDomainEventsDeadLetterBinding(
            @Qualifier("inventoryDomainEventsDeadLetterQueue") Queue queue,
            @Qualifier("commerceEventsDeadLetterExchange") TopicExchange exchange,
            @Value("${commerce.messaging.dead-letter.inventory-routing-key}") String routingKey
    ) {
        return BindingBuilder.bind(queue)
                .to(exchange)
                .with(routingKey);
    }
}