package dev.commerceflow.inventory_service.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

@Repository
public class ProcessedEventRepository {

    private static final String INSERT_IF_ABSENT = """
            INSERT INTO processed_events (
                consumer_name,
                event_id,
                event_type,
                processed_at
            )
            VALUES (?, ?, ?, ?)
            ON CONFLICT (consumer_name, event_id) DO NOTHING
            """;

    private final JdbcTemplate jdbcTemplate;

    public ProcessedEventRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean registerIfAbsent(
            String consumerName,
            UUID eventId,
            String eventType,
            Instant processedAt
    ) {

        int inserted = jdbcTemplate.update(
                INSERT_IF_ABSENT,
                consumerName,
                eventId,
                eventType,
                Timestamp.from(processedAt)
        );

        return inserted == 1;
    }
}