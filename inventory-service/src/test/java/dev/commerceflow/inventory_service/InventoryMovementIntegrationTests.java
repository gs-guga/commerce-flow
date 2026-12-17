package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryMovementRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import dev.commerceflow.inventory_service.client.CatalogProductClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;


@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class InventoryMovementIntegrationTests {

    @MockitoBean
    private CatalogProductClient catalogProductClient;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;



    @Test
    void shouldCreateEntryAndRecordMovement() throws Exception {
        UUID productId = UUID.randomUUID();
        inventoryItemRepository.saveAndFlush(new InventoryItem(productId, 10, 2));

        mockMvc.perform(post("/api/inventory/{productId}/movements", productId)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "type": "ENTRY",
                                    "quantity": 5,
                                    "reason": "Restock"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ENTRY"))
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.quantityBefore").value(10))
                .andExpect(jsonPath("$.quantityAfter").value(15));

        InventoryItem updatedItem = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(15, updatedItem.getQuantityOnHand());
        assertEquals(2, updatedItem.getQuantityReserved());

        assertEquals(
                1,
                inventoryMovementRepository
                        .findByProductIdOrderByCreatedAtDesc(
                                productId,
                                org.springframework.data.domain.PageRequest.of(0, 10)
                        )
                        .getTotalElements()
        );
    }

    @Test
    void shouldRejectExitWhenAvailableQuantityIsInsufficient() throws Exception {
        UUID productId = UUID.randomUUID();
        inventoryItemRepository.saveAndFlush(new InventoryItem(productId, 10, 7));

        mockMvc.perform(post("/api/inventory/{productId}/movements", productId)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "type": "EXIT",
                                    "quantity": 4,
                                    "reason": "Damaged goods"
                                }
                                """))
                .andExpect(status().isConflict());

        InventoryItem unchangedItem = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(10, unchangedItem.getQuantityOnHand());
        assertEquals(7, unchangedItem.getQuantityReserved());

        assertEquals(
                0,
                inventoryMovementRepository
                        .findByProductIdOrderByCreatedAtDesc(
                                productId,
                                org.springframework.data.domain.PageRequest.of(0, 10)
                        )
                        .getTotalElements()
        );
    }

    @Test
    void shouldDecreaseInventoryWithoutReducingReservedQuantity() throws Exception {
        UUID productId = UUID.randomUUID();
        inventoryItemRepository.saveAndFlush(new InventoryItem(productId, 10, 4));

        mockMvc.perform(post("/api/inventory/{productId}/movements", productId)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "type": "ADJUSTMENT",
                                    "adjustmentDirection": "DECREASE",
                                    "quantity": 6,
                                    "reason": "Physical inventory correction"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantityBefore").value(10))
                .andExpect(jsonPath("$.quantityAfter").value(4))
                .andExpect(jsonPath("$.adjustmentDirection").value("DECREASE"));

        InventoryItem updatedItem = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(4, updatedItem.getQuantityOnHand());
        assertEquals(4, updatedItem.getQuantityReserved());
        assertEquals(0, updatedItem.getQuantityAvailable());
    }

    @Test
    void shouldReturnPaginatedMovementHistory() throws Exception {
        UUID productId = UUID.randomUUID();
        inventoryItemRepository.saveAndFlush(new InventoryItem(productId, 10, 0));

        mockMvc.perform(post("/api/inventory/{productId}/movements", productId)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "type": "ENTRY",
                            "quantity": 5,
                            "reason": "First restock"
                        }
                        """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/inventory/{productId}/movements", productId)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].type").value("ENTRY"))
                .andExpect(jsonPath("$.content[0].quantityBefore").value(10))
                .andExpect(jsonPath("$.content[0].quantityAfter").value(15));
    }
    @Test
    void shouldCreateExitWhenAvailableQuantityIsSufficient() throws Exception {
        UUID productId = UUID.randomUUID();
        inventoryItemRepository.saveAndFlush(new InventoryItem(productId, 10, 3));

        mockMvc.perform(post("/api/inventory/{productId}/movements", productId)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "type": "EXIT",
                                "quantity": 4,
                                "reason": "Order dispatch"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantityBefore").value(10))
                .andExpect(jsonPath("$.quantityAfter").value(6));

        InventoryItem updatedItem = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(6, updatedItem.getQuantityOnHand());
        assertEquals(3, updatedItem.getQuantityReserved());
    }

    @Test
    void shouldIncreaseInventoryUsingAdjustment() throws Exception {
        UUID productId = UUID.randomUUID();
        inventoryItemRepository.saveAndFlush(new InventoryItem(productId, 10, 3));

        mockMvc.perform(post("/api/inventory/{productId}/movements", productId)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "type": "ADJUSTMENT",
                                "adjustmentDirection": "INCREASE",
                                "quantity": 5,
                                "reason": "Inventory correction"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantityBefore").value(10))
                .andExpect(jsonPath("$.quantityAfter").value(15));

        InventoryItem updatedItem = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(15, updatedItem.getQuantityOnHand());
        assertEquals(3, updatedItem.getQuantityReserved());
    }
}
