package dev.commerceflow.inventory_service.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        prefix = "spring.rabbitmq",
        name = "dynamic",
        havingValue = "true",
        matchIfMissing = true
)
public class RabbitTopologyInitializer implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(RabbitTopologyInitializer.class);

    private final AmqpAdmin amqpAdmin;
    private final TopicExchange commerceEventsExchange;

    public RabbitTopologyInitializer(
            AmqpAdmin amqpAdmin,
            TopicExchange commerceEventsExchange
    ) {
        this.amqpAdmin = amqpAdmin;
        this.commerceEventsExchange = commerceEventsExchange;
    }

    @Override
    public void run(ApplicationArguments args) {
        amqpAdmin.declareExchange(commerceEventsExchange);

        log.info(
                "RabbitMQ exchange '{}' declared successfully",
                commerceEventsExchange.getName()
        );
    }
}