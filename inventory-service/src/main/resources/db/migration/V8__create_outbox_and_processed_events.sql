CREATE TABLE outbox_events (
                               id UUID PRIMARY KEY,

                               event_id UUID NOT NULL,

                               event_type VARCHAR(160) NOT NULL,
                               event_version INTEGER NOT NULL,

                               producer VARCHAR(120) NOT NULL,

                               aggregate_type VARCHAR(120) NOT NULL,
                               aggregate_id UUID NOT NULL,
                               aggregate_version BIGINT NOT NULL,

                               correlation_id UUID NOT NULL,

                               occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,

                               event_payload TEXT NOT NULL,

                               status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

                               attempts INTEGER NOT NULL DEFAULT 0,

                               next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

                               locked_until TIMESTAMP WITH TIME ZONE,

                               created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

                               published_at TIMESTAMP WITH TIME ZONE,

                               last_error TEXT,

                               CONSTRAINT uk_outbox_events_event_id
                                   UNIQUE (event_id),

                               CONSTRAINT ck_outbox_events_status
                                   CHECK (status IN ('PENDING', 'PROCESSING', 'PUBLISHED')),

                               CONSTRAINT ck_outbox_events_version
                                   CHECK (event_version > 0),

                               CONSTRAINT ck_outbox_events_aggregate_version
                                   CHECK (aggregate_version >= 0),

                               CONSTRAINT ck_outbox_events_attempts
                                   CHECK (attempts >= 0)
);

CREATE INDEX idx_outbox_events_pending
    ON outbox_events (
                      status,
                      next_attempt_at,
                      created_at
        );

CREATE INDEX idx_outbox_events_processing_lease
    ON outbox_events (
                      status,
                      locked_until
        );

CREATE INDEX idx_outbox_events_aggregate
    ON outbox_events (
                      aggregate_id,
                      created_at
        );

CREATE INDEX idx_outbox_events_published_at
    ON outbox_events (
                      published_at
        )
    WHERE status = 'PUBLISHED';


CREATE TABLE processed_events (
                                  consumer_name VARCHAR(120) NOT NULL,

                                  event_id UUID NOT NULL,

                                  event_type VARCHAR(160) NOT NULL,

                                  processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                  CONSTRAINT pk_processed_events
                                      PRIMARY KEY (consumer_name, event_id)
);

CREATE INDEX idx_processed_events_processed_at
    ON processed_events (
                         processed_at
        );