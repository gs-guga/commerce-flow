package dev.commerceflow.inventory_service.config;

import dev.commerceflow.inventory_service.messaging.PermanentEventProcessingException;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryListener;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
public class RabbitConsumerRetryConfiguration {

    private static final Logger log =
            LoggerFactory.getLogger(RabbitConsumerRetryConfiguration.class);

    @Bean
    public RetryTemplate inventoryEventRetryTemplate(
            MeterRegistry meterRegistry,
            @Value("${commerce.messaging.retry.max-retries:3}") long maxRetries,
            @Value("${commerce.messaging.retry.initial-interval:5s}") Duration initialInterval,
            @Value("${commerce.messaging.retry.multiplier:6}") double multiplier,
            @Value("${commerce.messaging.retry.max-interval:2m}") Duration maxInterval
    ) {

        RetryPolicy retryPolicy = createRetryPolicy(
                maxRetries,
                initialInterval,
                multiplier,
                maxInterval
        );

        RetryTemplate retryTemplate = new RetryTemplate(retryPolicy);

        retryTemplate.setRetryListener(new RetryListener() {

            @Override
            public void beforeRetry(
                    RetryPolicy policy,
                    org.springframework.core.retry.Retryable<?> retryable
            ) {
                log.debug(
                        "Retrying event processing operation: {}",
                        retryable.getName()
                );
            }

            @Override
            public void onRetryPolicyExhaustion(
                    RetryPolicy policy,
                    org.springframework.core.retry.Retryable<?> retryable,
                    RetryException exception
            ) {
                if (exception.getRetryCount() > 0) {
                    meterRegistry.counter(
                            "commerce.messaging.consumer.retry.exhausted",
                            "consumer", "inventory-event-audit"
                    ).increment();

                    log.error(
                            "Inventory event retry policy exhausted. retries={}",
                            exception.getRetryCount()
                    );
                }
            }
        });

        return retryTemplate;
    }

    public static RetryPolicy createRetryPolicy(
            long maxRetries,
            Duration initialInterval,
            double multiplier,
            Duration maxInterval
    ) {

        if (maxRetries < 0) {
            throw new IllegalArgumentException(
                    "maxRetries must not be negative"
            );
        }

        if (initialInterval.isNegative()) {
            throw new IllegalArgumentException(
                    "initialInterval must not be negative"
            );
        }

        if (!Double.isFinite(multiplier) || multiplier <= 1.0) {
            throw new IllegalArgumentException(
                    "multiplier must be greater than 1"
            );
        }

        if (maxInterval.compareTo(initialInterval) < 0) {
            throw new IllegalArgumentException(
                    "maxInterval must be greater than or equal to initialInterval"
            );
        }

        return RetryPolicy.builder()
                .maxRetries(maxRetries)
                .delay(initialInterval)
                .multiplier(multiplier)
                .maxDelay(maxInterval)
                .excludes(PermanentEventProcessingException.class)
                .build();
    }
}
