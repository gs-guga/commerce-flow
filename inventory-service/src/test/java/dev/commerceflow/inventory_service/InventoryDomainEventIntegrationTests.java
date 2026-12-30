package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.client.CatalogProductClient;
import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.entity.InventoryReservation;
import dev.commerceflow.inventory_service.messaging.DomainEvent;
import dev.commerceflow.inventory_service.messaging.DomainEventPublisher;
import dev.commerceflow.inventory_service.messaging.InventoryEventPayloads;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryReservationRepository;
import dev.commerceflow.inventory_service.service.InventoryReservationExpirationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import org.mockito.ArgumentCaptor;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@InventoryIntegrationTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class InventoryDomainEventIntegrationTests {

    @MockitoBean
    private CatalogProductClient catalogProductClient;

    @MockitoBean(name = "testDomainEventPublisher")
    private DomainEventPublisher domainEventPublisher;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private InventoryReservationRepository inventoryReservationRepository;

    @Autowired
    private InventoryReservationExpirationService expirationService;

    @Test
    void shouldPublishReservationAndReleaseEventsAfterCommit()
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

        UUID reservationId = inventoryReservationRepository
                .findByProductIdAndIdempotencyKey(
                        productId,
                        idempotencyKey
                )
                .orElseThrow()
                .getId();

        mockMvc.perform(post(
                        "/api/inventory/reservations/{reservationId}/release",
                        reservationId
                )
                        .header(
                                "X-Correlation-ID",
                                correlationId.toString()
                        ))
                .andExpect(status().isOk());

        ArgumentCaptor<DomainEvent> eventCaptor =
                ArgumentCaptor.forClass(DomainEvent.class);

        verify(domainEventPublisher, times(2))
                .publish(eventCaptor.capture());

        DomainEvent<?> reservedEvent = eventCaptor.getAllValues().get(0);
        DomainEvent<?> releasedEvent = eventCaptor.getAllValues().get(1);

        assertEquals("inventory.reserved", reservedEvent.eventType());
        assertEquals("inventory.released", releasedEvent.eventType());

        assertEquals(correlationId, reservedEvent.correlationId());
        assertEquals(correlationId, releasedEvent.correlationId());

        InventoryEventPayloads.Reserved reservedPayload =
                (InventoryEventPayloads.Reserved) reservedEvent.payload();

        InventoryEventPayloads.Released releasedPayload =
                (InventoryEventPayloads.Released) releasedEvent.payload();

        assertEquals(productId, reservedPayload.productId());
        assertEquals(4L, reservedPayload.quantity());
        assertEquals("ACTIVE", reservedPayload.status().name());
        assertNotNull(reservedPayload.expiresAt());

        assertEquals(productId, releasedPayload.productId());
        assertEquals(4L, releasedPayload.quantity());
        assertEquals("RELEASED", releasedPayload.status().name());
        assertNotNull(releasedPayload.releasedAt());
    }

    @Test
    void shouldPublishExpirationEventAfterCommit() {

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

        assertEquals(true, expired);

        ArgumentCaptor<DomainEvent> eventCaptor =
                ArgumentCaptor.forClass(DomainEvent.class);

        verify(domainEventPublisher).publish(eventCaptor.capture());

        DomainEvent<?> event = eventCaptor.getValue();

        assertEquals(
                "inventory.reservation.expired",
                event.eventType()
        );

        InventoryEventPayloads.Expired payload =
                (InventoryEventPayloads.Expired) event.payload();

        assertEquals(productId, payload.productId());
        assertEquals(2L, payload.quantity());
        assertEquals("EXPIRED", payload.status().name());
        assertNotNull(payload.expiresAt());
    }

    private UUID createInventoryItem(long quantityOnHand) {

        UUID productId = UUID.randomUUID();

        inventoryItemRepository.saveAndFlush(
                new InventoryItem(productId, quantityOnHand, 0)
        );

        return productId;
    }
}