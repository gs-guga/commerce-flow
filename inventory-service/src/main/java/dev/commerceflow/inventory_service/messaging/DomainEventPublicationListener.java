package dev.commerceflow.inventory_service.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class DomainEventPublicationListener {

    private static final Logger log = LoggerFactory.getLogger(
            DomainEventPublicationListener.class
    );

    private final DomainEventPublisher domainEventPublisher;

    public DomainEventPublicationListener(
            DomainEventPublisher domainEventPublisher
    ) {
        this.domainEventPublisher = domainEventPublisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishAfterCommit(
            DomainEventPublicationRequested request
    ) {

        DomainEvent<?> event = request.event();

        try {

            domainEventPublisher.publish(event);

            log.info(
                    "Domain event published. eventId={}, eventType={}, correlationId={}",
                    event.eventId(),
                    event.eventType(),
                    event.correlationId()
            );

        } catch (RuntimeException exception) {

            log.error(
                    "Domain event publication failed after transaction commit. eventId={}, eventType={}, correlationId={}",
                    event.eventId(),
                    event.eventType(),
                    event.correlationId(),
                    exception
            );
        }
    }
}
