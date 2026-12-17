package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.client.CatalogProductClient;
import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@InventoryIntegrationTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class InventoryReservationIntegrationTests {

    @MockitoBean
    private CatalogProductClient catalogProductClient;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private InventoryReservationRepository inventoryReservationRepository;

    @Test
    void shouldCreateReservationAndMoveAvailableQuantityToReserved()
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
                                { "quantity": 4 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(productId.toString()))
                .andExpect(jsonPath("$.quantity").value(4))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.expiresAt").exists());

        InventoryItem item = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(10L, item.getQuantityOnHand());
        assertEquals(4L, item.getQuantityReserved());
        assertEquals(6L, item.getQuantityAvailable());

        assertTrue(inventoryReservationRepository
                .findByProductIdAndIdempotencyKey(productId, idempotencyKey)
                .isPresent());
    }

    @Test
    void shouldReturnExistingReservationWhenIdempotencyKeyIsReused()
            throws Exception {

        UUID productId = createInventoryItem(10);
        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":3}"))
                .andExpect(status().isCreated());

        UUID reservationId = inventoryReservationRepository
                .findByProductIdAndIdempotencyKey(productId, idempotencyKey)
                .orElseThrow()
                .getId();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(reservationId.toString()));

        InventoryItem item = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(3L, item.getQuantityReserved());
        assertTrue(
                inventoryReservationRepository
                        .findByProductIdAndIdempotencyKey(
                                productId,
                                idempotencyKey
                        )
                        .isPresent()
        );
    }

    @Test
    void shouldRejectDifferentReservationPayloadWithSameIdempotencyKey()
            throws Exception {

        UUID productId = createInventoryItem(10);
        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":3}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":2}"))
                .andExpect(status().isConflict());

        InventoryItem item = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(3L, item.getQuantityReserved());
        assertTrue(
                inventoryReservationRepository
                        .findByProductIdAndIdempotencyKey(
                                productId,
                                idempotencyKey
                        )
                        .isPresent()
        );
    }

    @Test
    void shouldRejectReservationWhenAvailableQuantityIsInsufficient()
            throws Exception {

        UUID productId = createInventoryItem(1);
        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":2}"))
                .andExpect(status().isConflict());

        InventoryItem item = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(0L, item.getQuantityReserved());

        assertTrue(inventoryReservationRepository
                .findByProductIdAndIdempotencyKey(productId, idempotencyKey)
                .isEmpty());
    }

    @Test
    void shouldReleaseReservationAndNotReleaseItTwice()
            throws Exception {

        UUID productId = createInventoryItem(10);
        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post(
                        "/api/inventory/{productId}/reservations",
                        productId
                )
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":4}"))
                .andExpect(status().isCreated());

        UUID reservationId = inventoryReservationRepository
                .findByProductIdAndIdempotencyKey(productId, idempotencyKey)
                .orElseThrow()
                .getId();

        mockMvc.perform(post(
                        "/api/inventory/reservations/{reservationId}/release",
                        reservationId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"));

        mockMvc.perform(post(
                        "/api/inventory/reservations/{reservationId}/release",
                        reservationId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"));

        InventoryItem item = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(10L, item.getQuantityOnHand());
        assertEquals(0L, item.getQuantityReserved());
        assertEquals(10L, item.getQuantityAvailable());
    }

    private UUID createInventoryItem(long quantityOnHand) {
        UUID productId = UUID.randomUUID();

        inventoryItemRepository.saveAndFlush(
                new InventoryItem(productId, quantityOnHand, 0)
        );

        return productId;
    }
}
