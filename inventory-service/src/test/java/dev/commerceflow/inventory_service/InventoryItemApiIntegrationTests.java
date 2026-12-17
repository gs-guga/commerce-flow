package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.client.CatalogProductClient;
import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@InventoryIntegrationTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class InventoryItemApiIntegrationTests {

    @MockitoBean
    private CatalogProductClient catalogProductClient;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Test
    void shouldCreateInventoryItemThroughApi() throws Exception {
        UUID productId = UUID.randomUUID();

        mockMvc.perform(post("/api/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": "%s",
                                    "quantityOnHand": 7
                                }
                                """.formatted(productId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(productId.toString()))
                .andExpect(jsonPath("$.quantityOnHand").value(7))
                .andExpect(jsonPath("$.quantityReserved").value(0))
                .andExpect(jsonPath("$.quantityAvailable").value(7));

        InventoryItem saved = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(7L, saved.getQuantityOnHand());
        assertEquals(0L, saved.getQuantityReserved());
    }

    @Test
    void shouldReturnConflictWhenInventoryAlreadyExistsForProduct()
            throws Exception {

        UUID productId = UUID.randomUUID();

        inventoryItemRepository.saveAndFlush(
                new InventoryItem(productId, 10, 0)
        );

        mockMvc.perform(post("/api/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": "%s",
                                    "quantityOnHand": 5
                                }
                                """.formatted(productId)))
                .andExpect(status().isConflict());

        InventoryItem unchanged = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(10L, unchanged.getQuantityOnHand());
    }
}