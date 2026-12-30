package dev.commerceflow.inventory_service.messaging;

import dev.commerceflow.inventory_service.entity.OutboxEvent;
import dev.commerceflow.inventory_service.service.OutboxEventService;
import io.micrometer.core.instrument.MeterRegistry;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
public class OutboxEventDispatcher {

    private static final Logger log = LoggerFactory.getLogger(
            OutboxEventDispatcher.class
    );

    private static final TypeReference<DomainEvent<JsonNode>> EVENT_TYPE =
            new TypeReference<>() {
            };

    private final OutboxEventService outboxEventService;
    private final DomainEventPublisher domainEventPublisher;
    private final JsonMapper jsonMapper;
    private final MeterRegistry meterRegistry;
    private final Duration publishedRetention;

    public OutboxEventDispatcher(
            OutboxEventService outboxEventService,
            DomainEventPublisher domainEventPublisher,
            JsonMapper jsonMapper,
            MeterRegistry meterRegistry,
            @Value("${commerce.messaging.outbox.published-retention:PT720H}")
            Duration publishedRetention
    ) {
        this.outboxEventService = outboxEventService;
        this.domainEventPublisher = domainEventPublisher;
        this.jsonMapper = jsonMapper;
        this.meterRegistry = meterRegistry;
        this.publishedRetention = publishedRetention;
    }

    @Scheduled(
            fixedDelayString = "${commerce.messaging.outbox.poll-interval-ms:1000}",
            initialDelayString = "${commerce.messaging.outbox.initial-delay-ms:1000}"
    )
    public void dispatchPendingEvents() {

        List<OutboxEvent> events;

        try {
            events = outboxEventService.claimBatch();
        } catch (RuntimeException exception) {

            log.error(
                    "Could not claim events from outbox",
                    exception
            );

            return;
        }

        if (events.isEmpty()) {
            return;
        }

        log.debug(
                "Claimed {} pending outbox events",
                events.size()
        );

        for (OutboxEvent outboxEvent : events) {
            dispatch(outboxEvent);
        }
    }

    private void dispatch(OutboxEvent outboxEvent) {

        try {
            DomainEvent<JsonNode> event = jsonMapper.readValue(
                    outboxEvent.getEventPayload(),
                    EVENT_TYPE
            );

            if (!outboxEvent.getEventId().equals(event.eventId())) {
                throw new IllegalStateException(
                        "Serialized eventId does not match outbox eventId"
                );
            }

            domainEventPublisher.publish(event);

            outboxEventService.markPublished(outboxEvent.getId());

            meterRegistry.counter(
                    "commerce.messaging.outbox.published",
                    "eventType",
                    outboxEvent.getEventType()
            ).increment();

            log.info(
                    "Outbox event published. eventId={}, eventType={}, aggregateId={}, correlationId={}",
                    outboxEvent.getEventId(),
                    outboxEvent.getEventType(),
                    outboxEvent.getAggregateId(),
                    outboxEvent.getCorrelationId()
            );

        } catch (Exception exception) {

            scheduleRetry(outboxEvent, exception);
        }
    }

    private void scheduleRetry(
            OutboxEvent outboxEvent,
            Exception failure
    ) {
        try {
            outboxEventService.scheduleRetry(
                    outboxEvent.getId(),
                    failure
            );

            meterRegistry.counter(
                    "commerce.messaging.outbox.publication.failures",
                    "eventType",
                    outboxEvent.getEventType()
            ).increment();

            log.error(
                    "Outbox publication failed. Event will remain pending for retry. eventId={}, eventType={}, correlationId={}, attemptsAfterFailure={}",
                    outboxEvent.getEventId(),
                    outboxEvent.getEventType(),
                    outboxEvent.getCorrelationId(),
                    outboxEvent.getAttempts() + 1,
                    failure
            );

        } catch (RuntimeException persistenceFailure) {

            log.error(
                    "Could not reschedule failed outbox event. The processing lease will allow recovery. eventId={}, eventType={}",
                    outboxEvent.getEventId(),
                    outboxEvent.getEventType(),
                    persistenceFailure
            );
        }
    }

    @Scheduled(
            cron = "${commerce.messaging.outbox.cleanup-cron:0 0 3 * * *}"
    )
    public void cleanupPublishedEvents() {

        int deleted = outboxEventService.cleanupPublishedEvents();

        if (deleted > 0) {
            log.info(
                    "Cleaned up {} published outbox events older than {}",
                    deleted,
                    publishedRetention
            );
        }
    }
}