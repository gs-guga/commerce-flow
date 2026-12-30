package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.client.CatalogProductClient;
import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.entity.InventoryReservation;
import dev.commerceflow.inventory_service.entity.OutboxEvent;
import dev.commerceflow.inventory_service.enums.OutboxStatus;
import dev.commerceflow.inventory_service.messaging.DomainEvent;
import dev.commerceflow.inventory_service.messaging.DomainEventPublisher;
import dev.commerceflow.inventory_service.messaging.EventPublicationException;
import dev.commerceflow.inventory_service.messaging.IdempotentInventoryEventProcessor;
import dev.commerceflow.inventory_service.messaging.InventoryEventHandler;
import dev.commerceflow.inventory_service.messaging.OutboxEventDispatcher;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryReservationRepository;
import dev.commerceflow.inventory_service.repository.OutboxEventRepository;
import dev.commerceflow.inventory_service.service.InventoryReservationExpirationService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@InventoryIntegrationTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class InventoryDomainEventIntegrationTests {

    private static final TypeReference<DomainEvent<JsonNode>> EVENT_TYPE =
            new TypeReference<>() {
            };

    @MockitoBean
    private CatalogProductClient catalogProductClient;

    @MockitoBean(name = "testDomainEventPublisher")
    private DomainEventPublisher domainEventPublisher;

    @MockitoBean
    private InventoryEventHandler inventoryEventHandler;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private InventoryReservationRepository inventoryReservationRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private InventoryReservationExpirationService expirationService;

    @Autowired
    private OutboxEventDispatcher outboxEventDispatcher;

    @Autowired
    private IdempotentInventoryEventProcessor idempotentProcessor;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clearMessagingState() {

        outboxEventRepository.deleteAll();

        jdbcTemplate.update("DELETE FROM processed_events");

        reset(domainEventPublisher);
        reset(inventoryEventHandler);
    }

    @Test
    void shouldPersistReservationAndReleaseEventsInTheSameTransaction()
            throws Exception {

        UUID productId = createInventoryItem(10);

        UUID correlationId = UUID.randomUUID();

        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header(
                                "X-Correlation-ID",
                                correlationId.toString()
                        )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 4
                                }
                                """))
                .andExpect(status().isCreated());

        InventoryReservation reservation =
                inventoryReservationRepository
                        .findByProductIdAndIdempotencyKey(
                                productId,
                                idempotencyKey
                        )
                        .orElseThrow();

        List<OutboxEvent> reservationEvents =
                outboxEventRepository
                        .findAllByAggregateIdOrderByCreatedAtAsc(
                                reservation.getId()
                        );

        assertEquals(1, reservationEvents.size());

        OutboxEvent reservedEvent = reservationEvents.get(0);

        assertEquals(
                "inventory.reserved",
                reservedEvent.getEventType()
        );

        assertEquals(
                OutboxStatus.PENDING,
                reservedEvent.getStatus()
        );

        assertEquals(
                correlationId,
                reservedEvent.getCorrelationId()
        );

        assertTrue(
                reservedEvent.getEventPayload().contains("\"eventId\"")
        );

        assertTrue(
                reservedEvent.getEventPayload()
                        .contains("\"inventory.reserved\"")
        );

        /*
         * Repetir a mesma solicitação não deve criar outro evento.
         */
        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header(
                                "X-Correlation-ID",
                                correlationId.toString()
                        )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 4
                                }
                                """))
                .andExpect(status().isCreated());

        assertEquals(
                1,
                outboxEventRepository
                        .findAllByAggregateIdOrderByCreatedAtAsc(
                                reservation.getId()
                        )
                        .size()
        );

        mockMvc.perform(post(
                        "/api/inventory/reservations/{reservationId}/release",
                        reservation.getId()
                )
                        .header(
                                "X-Correlation-ID",
                                correlationId.toString()
                        ))
                .andExpect(status().isOk());

        List<OutboxEvent> lifecycleEvents =
                outboxEventRepository
                        .findAllByAggregateIdOrderByCreatedAtAsc(
                                reservation.getId()
                        );

        assertEquals(2, lifecycleEvents.size());

        OutboxEvent releasedEvent = lifecycleEvents.get(1);

        assertEquals(
                "inventory.released",
                releasedEvent.getEventType()
        );

        assertEquals(
                correlationId,
                releasedEvent.getCorrelationId()
        );

        assertEquals(
                OutboxStatus.PENDING,
                releasedEvent.getStatus()
        );
    }

    @Test
    void shouldPersistExpirationEventInOutbox() {

        UUID productId = UUID.randomUUID();

        inventoryItemRepository.saveAndFlush(
                new InventoryItem(productId, 10, 2)
        );

        InventoryReservation reservation =
                inventoryReservationRepository.saveAndFlush(
                        new InventoryReservation(
                                productId,
                                2,
                                UUID.randomUUID().toString(),
                                Instant.now().minusSeconds(30)
                        )
                );

        boolean expired = expirationService.expireReservation(
                reservation.getId(),
                Instant.now()
        );

        assertTrue(expired);

        List<OutboxEvent> events =
                outboxEventRepository
                        .findAllByAggregateIdOrderByCreatedAtAsc(
                                reservation.getId()
                        );

        assertEquals(1, events.size());

        OutboxEvent event = events.get(0);

        assertEquals(
                "inventory.reservation.expired",
                event.getEventType()
        );

        assertEquals(
                OutboxStatus.PENDING,
                event.getStatus()
        );

        assertTrue(
                event.getEventPayload().contains("\"EXPIRED\"")
        );
    }

    @Test
    void shouldKeepEventPendingWhenRabbitPublicationFails()
            throws Exception {

        UUID productId = createInventoryItem(10);

        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 3
                                }
                                """))
                .andExpect(status().isCreated());

        InventoryReservation reservation =
                inventoryReservationRepository
                        .findByProductIdAndIdempotencyKey(
                                productId,
                                idempotencyKey
                        )
                        .orElseThrow();

        OutboxEvent event = outboxEventRepository
                .findAllByAggregateIdOrderByCreatedAtAsc(
                        reservation.getId()
                )
                .get(0);

        doThrow(new EventPublicationException("RabbitMQ unavailable"))
                .when(domainEventPublisher)
                .publish(any());

        outboxEventDispatcher.dispatchPendingEvents();

        OutboxEvent afterFailure = outboxEventRepository
                .findById(event.getId())
                .orElseThrow();

        assertEquals(
                OutboxStatus.PENDING,
                afterFailure.getStatus()
        );

        assertEquals(1, afterFailure.getAttempts());

        assertNotNull(afterFailure.getLastError());
        assertNotNull(afterFailure.getNextAttemptAt());

        assertNull(afterFailure.getLockedUntil());

        verify(domainEventPublisher, times(1)).publish(any());
    }

    @Test
    void shouldMarkEventAsPublishedAfterPublisherReturns()
            throws Exception {

        UUID productId = createInventoryItem(10);

        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 2
                                }
                                """))
                .andExpect(status().isCreated());

        InventoryReservation reservation =
                inventoryReservationRepository
                        .findByProductIdAndIdempotencyKey(
                                productId,
                                idempotencyKey
                        )
                        .orElseThrow();

        OutboxEvent event = outboxEventRepository
                .findAllByAggregateIdOrderByCreatedAtAsc(
                        reservation.getId()
                )
                .get(0);

        outboxEventDispatcher.dispatchPendingEvents();

        OutboxEvent publishedEvent = outboxEventRepository
                .findById(event.getId())
                .orElseThrow();

        assertEquals(
                OutboxStatus.PUBLISHED,
                publishedEvent.getStatus()
        );

        assertNotNull(publishedEvent.getPublishedAt());

        verify(domainEventPublisher, times(1)).publish(any());
    }

    @Test
    void shouldProcessAnEventOnlyOnceWhenItIsDeliveredRepeatedly()
            throws Exception {

        UUID productId = createInventoryItem(10);

        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 2
                                }
                                """))
                .andExpect(status().isCreated());

        InventoryReservation reservation =
                inventoryReservationRepository
                        .findByProductIdAndIdempotencyKey(
                                productId,
                                idempotencyKey
                        )
                        .orElseThrow();

        OutboxEvent outboxEvent = outboxEventRepository
                .findAllByAggregateIdOrderByCreatedAtAsc(
                        reservation.getId()
                )
                .get(0);

        DomainEvent<JsonNode> event = jsonMapper.readValue(
                outboxEvent.getEventPayload(),
                EVENT_TYPE
        );

        boolean firstProcessing = idempotentProcessor.process(event);

        boolean duplicateProcessing = idempotentProcessor.process(event);

        assertTrue(firstProcessing);
        assertFalse(duplicateProcessing);

        verify(inventoryEventHandler, times(1)).handle(event);
    }

    @Test
    void shouldRollbackProcessedMarkerWhenHandlerFails()
            throws Exception {

        UUID productId = createInventoryItem(10);

        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 1
                                }
                                """))
                .andExpect(status().isCreated());

        InventoryReservation reservation =
                inventoryReservationRepository
                        .findByProductIdAndIdempotencyKey(
                                productId,
                                idempotencyKey
                        )
                        .orElseThrow();

        OutboxEvent outboxEvent = outboxEventRepository
                .findAllByAggregateIdOrderByCreatedAtAsc(
                        reservation.getId()
                )
                .get(0);

        DomainEvent<JsonNode> event = jsonMapper.readValue(
                outboxEvent.getEventPayload(),
                EVENT_TYPE
        );

        doThrow(new IllegalStateException("Simulated handler failure"))
                .when(inventoryEventHandler)
                .handle(event);

        assertThrows(
                IllegalStateException.class,
                () -> idempotentProcessor.process(event)
        );

        reset(inventoryEventHandler);

        assertTrue(idempotentProcessor.process(event));

        verify(inventoryEventHandler, times(1)).handle(event);
    }

    private UUID createInventoryItem(long quantityOnHand) {

        UUID productId = UUID.randomUUID();

        inventoryItemRepository.saveAndFlush(
                new InventoryItem(productId, quantityOnHand, 0)
        );

        return productId;
    }
}