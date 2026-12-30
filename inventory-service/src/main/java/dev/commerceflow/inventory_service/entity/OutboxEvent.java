package dev.commerceflow.inventory_service.entity;

import dev.commerceflow.inventory_service.enums.OutboxStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @Column(name = "event_type", nullable = false, length = 160)
    private String eventType;

    @Column(name = "event_version", nullable = false)
    private int eventVersion;

    @Column(name = "producer", nullable = false, length = 120)
    private String producer;

    @Column(name = "aggregate_type", nullable = false, length = 120)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(name = "aggregate_version", nullable = false)
    private long aggregateVersion;

    @Column(name = "correlation_id", nullable = false)
    private UUID correlationId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(
            name = "event_payload",
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String eventPayload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OutboxStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    protected OutboxEvent() {
    }

    public OutboxEvent(
            UUID eventId,
            String eventType,
            int eventVersion,
            String producer,
            String aggregateType,
            UUID aggregateId,
            long aggregateVersion,
            UUID correlationId,
            Instant occurredAt,
            String eventPayload
    ) {
        this.id = UUID.randomUUID();

        this.eventId = Objects.requireNonNull(eventId);
        this.eventType = Objects.requireNonNull(eventType);
        this.eventVersion = eventVersion;
        this.producer = Objects.requireNonNull(producer);
        this.aggregateType = Objects.requireNonNull(aggregateType);
        this.aggregateId = Objects.requireNonNull(aggregateId);
        this.aggregateVersion = aggregateVersion;
        this.correlationId = Objects.requireNonNull(correlationId);
        this.occurredAt = Objects.requireNonNull(occurredAt);
        this.eventPayload = Objects.requireNonNull(eventPayload);

        this.status = OutboxStatus.PENDING;
        this.attempts = 0;
        this.nextAttemptAt = Instant.now();
        this.createdAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }

        if (nextAttemptAt == null) {
            nextAttemptAt = createdAt;
        }
    }

    public void claim(Instant now, Duration leaseDuration) {

        if (status == OutboxStatus.PUBLISHED) {
            throw new IllegalStateException(
                    "Published outbox events cannot be claimed"
            );
        }

        status = OutboxStatus.PROCESSING;
        lockedUntil = now.plus(leaseDuration);
    }

    public void markPublished(Instant publishedAt) {

        if (status == OutboxStatus.PUBLISHED) {
            return;
        }

        status = OutboxStatus.PUBLISHED;
        this.publishedAt = publishedAt;
        lockedUntil = null;
        lastError = null;
    }

    public void scheduleRetry(
            Instant now,
            Duration delay,
            String errorMessage
    ) {
        if (status == OutboxStatus.PUBLISHED) {
            return;
        }

        attempts++;

        status = OutboxStatus.PENDING;

        nextAttemptAt = now.plus(delay);

        lockedUntil = null;

        lastError = truncateError(errorMessage);
    }

    private String truncateError(String error) {

        if (error == null) {
            return null;
        }

        int maxLength = 4000;

        return error.length() <= maxLength
                ? error
                : error.substring(0, maxLength);
    }

    public UUID getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public int getEventVersion() {
        return eventVersion;
    }

    public String getProducer() {
        return producer;
    }

    public String getAggregateType() {
        return aggregateType;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public long getAggregateVersion() {
        return aggregateVersion;
    }

    public UUID getCorrelationId() {
        return correlationId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getEventPayload() {
        return eventPayload;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public String getLastError() {
        return lastError;
    }
}