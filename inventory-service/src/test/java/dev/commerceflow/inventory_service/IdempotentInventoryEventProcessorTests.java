package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.messaging.DomainEvent;
import dev.commerceflow.inventory_service.messaging.IdempotentInventoryEventProcessor;
import dev.commerceflow.inventory_service.messaging.InventoryEventHandler;
import dev.commerceflow.inventory_service.repository.ProcessedEventRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;

class IdempotentInventoryEventProcessorTests {

    private ProcessedEventRepository processedEventRepository;

    private InventoryEventHandler eventHandler;

    private IdempotentInventoryEventProcessor processor;

    private DomainEvent<JsonNode> event;

    @BeforeEach
    void setUp() {

        processedEventRepository = mock(ProcessedEventRepository.class);

        eventHandler = mock(InventoryEventHandler.class);

        processor = new IdempotentInventoryEventProcessor(
                processedEventRepository,
                eventHandler
        );

        JsonMapper mapper = JsonMapper.builder()
                .findAndAddModules()
                .build();

        event = new DomainEvent<>(
                UUID.randomUUID(),
                "inventory.reserved",
                1,
                Instant.now(),
                "inventory-service",
                "InventoryReservation",
                UUID.randomUUID(),
                0,
                UUID.randomUUID(),
                null,
                mapper.createObjectNode()
        );
    }

    @Test
    void shouldRegisterAndProcessANewEvent() {

        when(processedEventRepository.registerIfAbsent(
                any(),
                any(),
                any(),
                any()
        )).thenReturn(true);

        boolean processed = processor.process(event);

        assertTrue(processed);

        verify(processedEventRepository).registerIfAbsent(
                eq("inventory-event-audit"),
                eq(event.eventId()),
                eq(event.eventType()),
                any()
        );

        verify(eventHandler).handle(event);
    }

    @Test
    void shouldIgnoreAnAlreadyProcessedEvent() {

        when(processedEventRepository.registerIfAbsent(
                any(),
                any(),
                any(),
                any()
        )).thenReturn(false);

        boolean processed = processor.process(event);

        assertFalse(processed);

        verify(eventHandler, never()).handle(any());
    }

    @Test
    void shouldPropagateHandlerFailures() {

        when(processedEventRepository.registerIfAbsent(
                any(),
                any(),
                any(),
                any()
        )).thenReturn(true);

        doThrow(new IllegalStateException("Handler failure"))
                .when(eventHandler)
                .handle(event);

        assertThrows(
                IllegalStateException.class,
                () -> processor.process(event)
        );

        verify(eventHandler, times(1)).handle(event);
    }
}