package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.config.RabbitMessagingConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RabbitMessagingConfigurationTests {

    private final RabbitMessagingConfiguration configuration =
            new RabbitMessagingConfiguration();

    @Test
    void shouldDeclareDurableTopicExchanges() {

        TopicExchange main = configuration.commerceEventsExchange(
                "commerce.events"
        );

        TopicExchange deadLetter =
                configuration.commerceEventsDeadLetterExchange(
                        "commerce.events.dlx"
                );

        assertEquals("commerce.events", main.getName());
        assertEquals("topic", main.getType());

        assertEquals("commerce.events.dlx", deadLetter.getName());
        assertEquals("topic", deadLetter.getType());
    }

    @Test
    void shouldConfigureQuorumQueueWithAtLeastOnceDeadLettering() {

        Queue queue = configuration.inventoryDomainEventsQueue(
                "q.inventory-service.inventory-events.v1",
                "commerce.events.dlx",
                "inventory.inventory-events.dlq.v1"
        );

        assertEquals(true, queue.isDurable());

        assertEquals(
                "quorum",
                queue.getArguments().get("x-queue-type")
        );

        assertEquals(
                "at-least-once",
                queue.getArguments().get("x-dead-letter-strategy")
        );

        assertEquals(
                "reject-publish",
                queue.getArguments().get("x-overflow")
        );

        assertEquals(
                "commerce.events.dlx",
                queue.getArguments().get("x-dead-letter-exchange")
        );

        assertEquals(
                "inventory.inventory-events.dlq.v1",
                queue.getArguments().get("x-dead-letter-routing-key")
        );
    }

    @Test
    void shouldBindAllInventoryV1EventsAndDeadLetterQueue() {

        Queue source = configuration.inventoryDomainEventsQueue(
                "q.inventory-service.inventory-events.v1",
                "commerce.events.dlx",
                "inventory.inventory-events.dlq.v1"
        );

        Queue deadLetter =
                configuration.inventoryDomainEventsDeadLetterQueue(
                        "q.dlq.inventory-service.inventory-events.v1"
                );

        TopicExchange main = configuration.commerceEventsExchange(
                "commerce.events"
        );

        TopicExchange dlx =
                configuration.commerceEventsDeadLetterExchange(
                        "commerce.events.dlx"
                );

        Binding reserved =
                configuration.inventoryReservedBinding(source, main);

        Binding released =
                configuration.inventoryReleasedBinding(source, main);

        Binding expired =
                configuration.inventoryReservationExpiredBinding(
                        source,
                        main
                );

        Binding dead =
                configuration.inventoryDomainEventsDeadLetterBinding(
                        deadLetter,
                        dlx,
                        "inventory.inventory-events.dlq.v1"
                );

        assertEquals("inventory.reserved.v1", reserved.getRoutingKey());
        assertEquals("inventory.released.v1", released.getRoutingKey());

        assertEquals(
                "inventory.reservation.expired.v1",
                expired.getRoutingKey()
        );

        assertEquals(
                "inventory.inventory-events.dlq.v1",
                dead.getRoutingKey()
        );
    }
}
