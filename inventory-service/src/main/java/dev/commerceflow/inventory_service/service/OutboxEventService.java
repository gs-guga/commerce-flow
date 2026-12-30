package dev.commerceflow.inventory_service.service;

import dev.commerceflow.inventory_service.entity.OutboxEvent;

import dev.commerceflow.inventory_service.enums.OutboxStatus;
import dev.commerceflow.inventory_service.repository.OutboxEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OutboxEventService {

    private final OutboxEventRepository repository;

    private final int batchSize;
    private final Duration claimLease;
    private final Duration initialRetryInterval;
    private final double retryMultiplier;
    private final Duration maxRetryInterval;
    private final Duration publishedRetention;

    public OutboxEventService(
            OutboxEventRepository repository,
            @Value("${commerce.messaging.outbox.batch-size:25}")
            int batchSize,
            @Value("${commerce.messaging.outbox.claim-lease:PT10M}")
            Duration claimLease,
            @Value("${commerce.messaging.outbox.retry.initial-interval:5s}")
            Duration initialRetryInterval,
            @Value("${commerce.messaging.outbox.retry.multiplier:2}")
            double retryMultiplier,
            @Value("${commerce.messaging.outbox.retry.max-interval:5m}")
            Duration maxRetryInterval,
            @Value("${commerce.messaging.outbox.published-retention:PT720H}")
            Duration publishedRetention
    ) {
        this.repository = repository;
        this.batchSize = batchSize;
        this.claimLease = claimLease;
        this.initialRetryInterval = initialRetryInterval;
        this.retryMultiplier = retryMultiplier;
        this.maxRetryInterval = maxRetryInterval;
        this.publishedRetention = publishedRetention;

        validateConfiguration();
    }

    @Transactional
    public List<OutboxEvent> claimBatch() {

        Instant now = Instant.now();

        List<OutboxEvent> events = repository.findNextBatchForUpdate(
                now,
                batchSize
        );

        for (OutboxEvent event : events) {
            event.claim(now, claimLease);
        }

        return List.copyOf(events);
    }

    @Transactional
    public void markPublished(UUID outboxId) {

        OutboxEvent event = repository.findById(outboxId)
                .orElseThrow(() -> new IllegalStateException(
                        "Outbox event not found: " + outboxId
                ));

        event.markPublished(Instant.now());
    }

    @Transactional
    public void scheduleRetry(
            UUID outboxId,
            Throwable failure
    ) {

        OutboxEvent event = repository.findById(outboxId)
                .orElseThrow(() -> new IllegalStateException(
                        "Outbox event not found: " + outboxId
                ));

        if (event.getStatus() == OutboxStatus.PUBLISHED) {
            return;
        }

        int nextAttempt = event.getAttempts() + 1;

        Duration retryDelay = calculateRetryDelay(nextAttempt);

        String errorMessage = failure.getClass().getSimpleName()
                + ": "
                + failure.getMessage();

        event.scheduleRetry(
                Instant.now(),
                retryDelay,
                errorMessage
        );
    }

    @Transactional
    public int cleanupPublishedEvents() {

        Instant cutoff = Instant.now().minus(publishedRetention);

        return repository.deletePublishedBefore(
                OutboxStatus.PUBLISHED,
                cutoff
        );
    }

    private Duration calculateRetryDelay(int attempt) {

        double delayMillis = initialRetryInterval.toMillis();

        double maximumMillis = maxRetryInterval.toMillis();

        for (int i = 1; i < attempt; i++) {

            delayMillis = Math.min(
                    delayMillis * retryMultiplier,
                    maximumMillis
            );
        }

        return Duration.ofMillis(
                Math.max(
                        1,
                        (long) Math.min(delayMillis, maximumMillis)
                )
        );
    }

    private void validateConfiguration() {

        if (batchSize < 1) {
            throw new IllegalArgumentException(
                    "Outbox batch size must be positive"
            );
        }

        if (claimLease.isNegative() || claimLease.isZero()) {
            throw new IllegalArgumentException(
                    "Outbox claim lease must be positive"
            );
        }

        if (initialRetryInterval.isNegative()
                || initialRetryInterval.isZero()) {

            throw new IllegalArgumentException(
                    "Outbox retry interval must be positive"
            );
        }

        if (!Double.isFinite(retryMultiplier)
                || retryMultiplier < 1.0) {

            throw new IllegalArgumentException(
                    "Outbox retry multiplier must be at least 1"
            );
        }

        if (maxRetryInterval.compareTo(initialRetryInterval) < 0) {
            throw new IllegalArgumentException(
                    "Maximum retry interval cannot be smaller than initial interval"
            );
        }

        if (publishedRetention.isNegative()
                || publishedRetention.isZero()) {

            throw new IllegalArgumentException(
                    "Published retention must be positive"
            );
        }
    }
}