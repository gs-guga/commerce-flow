package dev.commerceflow.inventory_service.repository;

import dev.commerceflow.inventory_service.entity.OutboxEvent;
import dev.commerceflow.inventory_service.enums.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, UUID> {

    Optional<OutboxEvent> findByEventId(UUID eventId);

    List<OutboxEvent> findAllByAggregateIdOrderByCreatedAtAsc(
            UUID aggregateId
    );

    @Query(
            value = """
                    SELECT *
                    FROM outbox_events
                    WHERE (
                        (
                            status = 'PENDING'
                            AND next_attempt_at <= :now
                        )
                        OR
                        (
                            status = 'PROCESSING'
                            AND locked_until IS NOT NULL
                            AND locked_until <= :now
                        )
                    )
                    ORDER BY created_at ASC, id ASC
                    LIMIT :batchSize
                    FOR UPDATE SKIP LOCKED
                    """,
            nativeQuery = true
    )
    List<OutboxEvent> findNextBatchForUpdate(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize
    );

    @Modifying
    @Query("""
            DELETE FROM OutboxEvent event
            WHERE event.status = :status
              AND event.publishedAt < :cutoff
            """)
    int deletePublishedBefore(
            @Param("status") OutboxStatus status,
            @Param("cutoff") Instant cutoff
    );
}