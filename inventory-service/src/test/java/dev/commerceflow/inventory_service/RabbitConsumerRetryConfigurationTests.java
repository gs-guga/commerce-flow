package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.config.RabbitConsumerRetryConfiguration;
import dev.commerceflow.inventory_service.messaging.PermanentEventProcessingException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.util.backoff.BackOffExecution;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RabbitConsumerRetryConfigurationTests {

    @Test
    void shouldUseFiveThirtyAndOneHundredTwentySecondBackoff() {

        RetryPolicy policy =
                RabbitConsumerRetryConfiguration.createRetryPolicy(
                        3,
                        Duration.ofSeconds(5),
                        6.0,
                        Duration.ofMinutes(2)
                );

        BackOffExecution execution = policy.getBackOff().start();

        assertEquals(5_000L, execution.nextBackOff());
        assertEquals(30_000L, execution.nextBackOff());
        assertEquals(120_000L, execution.nextBackOff());
        assertEquals(BackOffExecution.STOP, execution.nextBackOff());
    }

    @Test
    void shouldAllowThreeRetriesAfterInitialTransientFailure() {

        RetryPolicy policy =
                RabbitConsumerRetryConfiguration.createRetryPolicy(
                        3,
                        Duration.ofMillis(1),
                        6.0,
                        Duration.ofMinutes(2)
                );

        RetryTemplate retryTemplate = new RetryTemplate(policy);

        AtomicInteger attempts = new AtomicInteger();

        RetryException exception = assertThrows(
                RetryException.class,
                () -> retryTemplate.execute(() -> {
                    attempts.incrementAndGet();
                    throw new IllegalStateException(
                            "temporary dependency failure"
                    );
                })
        );

        assertEquals(4, attempts.get());
        assertEquals(3, exception.getRetryCount());
    }

    @Test
    void shouldRecordRetryExhaustion() {

        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        RetryTemplate retryTemplate =
                new RabbitConsumerRetryConfiguration()
                        .inventoryEventRetryTemplate(
                                registry,
                                3,
                                Duration.ofMillis(1),
                                6.0,
                                Duration.ofMinutes(2)
                        );

        AtomicInteger attempts = new AtomicInteger();

        assertThrows(
                RetryException.class,
                () -> retryTemplate.execute(() -> {
                    attempts.incrementAndGet();
                    throw new IllegalStateException("transient failure");
                })
        );

        assertEquals(4, attempts.get());

        assertEquals(
                1.0,
                registry.get(
                                "commerce.messaging.consumer.retry.exhausted"
                        )
                        .tag("consumer", "inventory-event-audit")
                        .counter()
                        .count()
        );
    }

    @Test
    void shouldNotRetryPermanentContractFailures() {

        RetryPolicy policy =
                RabbitConsumerRetryConfiguration.createRetryPolicy(
                        3,
                        Duration.ofMillis(1),
                        6.0,
                        Duration.ofMinutes(2)
                );

        RetryTemplate retryTemplate = new RetryTemplate(policy);

        AtomicInteger attempts = new AtomicInteger();

        RetryException exception = assertThrows(
                RetryException.class,
                () -> retryTemplate.execute(() -> {
                    attempts.incrementAndGet();
                    throw new PermanentEventProcessingException(
                            "invalid contract"
                    );
                })
        );

        assertEquals(1, attempts.get());
        assertEquals(0, exception.getRetryCount());

        assertTrue(
                policy.shouldRetry(
                        new IllegalStateException("temporary")
                )
        );

        assertFalse(
                policy.shouldRetry(
                        new PermanentEventProcessingException(
                                "invalid contract"
                        )
                )
        );
    }
}