package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.security.test.context.support.WithMockUser;


@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "CUSTOMER")
class InventoryControllerIntegrationTests {


    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;



    @Test
    void shouldFindInventoryByProductIdAndReturnAvailability() throws Exception {
        UUID productId = UUID.randomUUID();
        inventoryItemRepository.saveAndFlush(new InventoryItem(productId, 12, 5));

        mockMvc.perform(get("/api/inventory/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(productId.toString()))
                .andExpect(jsonPath("$.quantityOnHand").value(12))
                .andExpect(jsonPath("$.quantityReserved").value(5))
                .andExpect(jsonPath("$.quantityAvailable").value(7))
                .andExpect(jsonPath("$.version").doesNotExist());
    }

    @Test
    void shouldReturnPaginatedInventoryItems() throws Exception {
        inventoryItemRepository.saveAndFlush(new InventoryItem(UUID.randomUUID(), 10, 0));
        inventoryItemRepository.saveAndFlush(new InventoryItem(UUID.randomUUID(), 8, 3));
        inventoryItemRepository.saveAndFlush(new InventoryItem(UUID.randomUUID(), 6, 2));

        mockMvc.perform(get("/api/inventory")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "createdAt,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.size").value(2));
    }

    @Test
    void shouldReturnNotFoundWhenProductHasNoInventoryItem() throws Exception {
        mockMvc.perform(get("/api/inventory/{productId}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldEnforceUniqueProductIdInDatabase() {
        UUID productId = UUID.randomUUID();
        inventoryItemRepository.saveAndFlush(new InventoryItem(productId, 10, 0));

        assertTrue(inventoryItemRepository.existsByProductId(productId));
        assertThrows(DataIntegrityViolationException.class,
                () -> inventoryItemRepository.saveAndFlush(new InventoryItem(productId, 5, 0)));
    }
}
