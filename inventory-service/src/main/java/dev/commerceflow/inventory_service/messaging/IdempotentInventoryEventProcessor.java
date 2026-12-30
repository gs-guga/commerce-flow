package dev.commerceflow.inventory_service.messaging;

import dev.commerceflow.inventory_service.repository.ProcessedEventRepository;
import tools.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class IdempotentInventoryEventProcessor {

    private static final String CONSUMER_NAME =
            "inventory-event-audit";

    private final ProcessedEventRepository processedEventRepository;

    private final InventoryEventHandler eventHandler;

    public IdempotentInventoryEventProcessor(
            ProcessedEventRepository processedEventRepository,
            InventoryEventHandler eventHandler
    ) {
        this.processedEventRepository = processedEventRepository;
        this.eventHandler = eventHandler;
    }

    @Transactional
    public boolean process(DomainEvent<JsonNode> event) {

        boolean registered = processedEventRepository.registerIfAbsent(
                CONSUMER_NAME,
                event.eventId(),
                event.eventType(),
                Instant.now()
        );

        if (!registered) {
            return false;
        }

        /*
         * O handler executa na mesma transação do registro de idempotência.
         *
         * Se o handler falhar, o INSERT em processed_events também
         * será revertido. O RabbitMQ poderá entregar a mensagem novamente.
         */
        eventHandler.handle(event);

        return true;
    }
}