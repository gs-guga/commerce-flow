package dev.commerceflow.inventory_service.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RabbitMessagingConfiguration {

    @Bean
    public JacksonJsonMessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public TopicExchange commerceEventsExchange(
            @Value("${commerce.messaging.exchange}") String exchangeName
    ) {
        return new TopicExchange(
                exchangeName,
                true,
                false
        );
    }
}