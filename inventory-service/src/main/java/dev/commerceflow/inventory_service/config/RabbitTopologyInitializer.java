package dev.commerceflow.inventory_service.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Exchange;
import org.springframework.amqp.core.Queue;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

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
    private final List<Exchange> exchanges;
    private final List<Queue> queues;
    private final List<Binding> bindings;

    public RabbitTopologyInitializer(
            AmqpAdmin amqpAdmin,
            List<Exchange> exchanges,
            List<Queue> queues,
            List<Binding> bindings
    ) {
        this.amqpAdmin = amqpAdmin;
        this.exchanges = exchanges;
        this.queues = queues;
        this.bindings = bindings;
    }

    @Override
    public void run(ApplicationArguments args) {
        exchanges.forEach(amqpAdmin::declareExchange);
        queues.forEach(amqpAdmin::declareQueue);
        bindings.forEach(amqpAdmin::declareBinding);

        log.info(
                "RabbitMQ topology declared. exchanges={}, queues={}, bindings={}",
                exchanges.size(),
                queues.size(),
                bindings.size()
        );
    }
}