package dev.commerceflow.inventory_service.service;

import dev.commerceflow.inventory_service.dto.InventoryItemResponse;
import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.exception.InventoryItemNotFoundException;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class InventoryService {

    private final InventoryItemRepository inventoryItemRepository;

    public InventoryService(InventoryItemRepository inventoryItemRepository) {
        this.inventoryItemRepository = inventoryItemRepository;
    }

    @Transactional(readOnly = true)
    public InventoryItemResponse findByProductId(UUID productId) {
        InventoryItem inventoryItem = inventoryItemRepository.findByProductId(productId)
                .orElseThrow(() -> new InventoryItemNotFoundException(productId));

        return toResponse(inventoryItem);
    }

    @Transactional(readOnly = true)
    public Page<InventoryItemResponse> findAll(Pageable pageable) {
        return inventoryItemRepository.findAll(pageable)
                .map(this::toResponse);
    }

    private InventoryItemResponse toResponse(InventoryItem inventoryItem) {
        return new InventoryItemResponse(
                inventoryItem.getId(),
                inventoryItem.getProductId(),
                inventoryItem.getQuantityOnHand(),
                inventoryItem.getQuantityReserved(),
                inventoryItem.getQuantityAvailable(),
                inventoryItem.getCreatedAt(),
                inventoryItem.getUpdatedAt()
        );
    }
}
