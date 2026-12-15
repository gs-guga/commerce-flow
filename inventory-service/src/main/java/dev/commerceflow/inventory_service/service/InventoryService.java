package dev.commerceflow.inventory_service.service;

import dev.commerceflow.inventory_service.dto.CreateInventoryMovementRequest;
import dev.commerceflow.inventory_service.dto.InventoryItemResponse;
import dev.commerceflow.inventory_service.dto.InventoryMovementResponse;
import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.entity.InventoryMovement;
import dev.commerceflow.inventory_service.enums.InventoryAdjustmentDirection;
import dev.commerceflow.inventory_service.enums.InventoryMovementType;
import dev.commerceflow.inventory_service.exception.InventoryItemNotFoundException;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryMovementRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class InventoryService {

    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryMovementRepository inventoryMovementRepository;

    public InventoryService(
            InventoryItemRepository inventoryItemRepository,
            InventoryMovementRepository inventoryMovementRepository
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.inventoryMovementRepository = inventoryMovementRepository;
    }

    @Transactional(readOnly = true)
    public InventoryItemResponse findByProductId(UUID productId) {
        InventoryItem inventoryItem = findInventoryItem(productId);
        return toResponse(inventoryItem);
    }

    @Transactional(readOnly = true)
    public Page<InventoryItemResponse> findAll(Pageable pageable) {
        return inventoryItemRepository.findAll(pageable)
                .map(this::toResponse);
    }

    @Transactional
    public InventoryMovementResponse createMovement(
            UUID productId,
            CreateInventoryMovementRequest request
    ) {
        InventoryItem inventoryItem = findInventoryItem(productId);

        long quantity = request.quantity();
        validateQuantity(quantity);

        long previousQuantity = inventoryItem.getQuantityOnHand();
        long newQuantity = calculateNewQuantity(inventoryItem, request);

        inventoryItem.updateQuantities(
                newQuantity,
                inventoryItem.getQuantityReserved()
        );

        // Persiste a alteração do estoque dentro da transação.
        // Se o histórico falhar, a transação também será revertida.
        inventoryItemRepository.saveAndFlush(inventoryItem);

        InventoryMovement movement = new InventoryMovement(
                productId,
                request.type(),
                request.adjustmentDirection(),
                quantity,
                previousQuantity,
                newQuantity,
                request.reason()
        );

        InventoryMovement savedMovement = inventoryMovementRepository.save(movement);

        return toMovementResponse(savedMovement);
    }

    @Transactional(readOnly = true)
    public Page<InventoryMovementResponse> findMovements(
            UUID productId,
            Pageable pageable
    ) {
        findInventoryItem(productId);

        return inventoryMovementRepository
                .findByProductIdOrderByCreatedAtDesc(productId, pageable)
                .map(this::toMovementResponse);
    }

    private long calculateNewQuantity(
            InventoryItem inventoryItem,
            CreateInventoryMovementRequest request
    ) {
        long currentQuantity = inventoryItem.getQuantityOnHand();
        long availableQuantity = inventoryItem.getQuantityAvailable();
        long movementQuantity = request.quantity();

        return switch (request.type()) {
            case ENTRY -> calculateEntry(currentQuantity, request);
            case EXIT -> calculateExit(currentQuantity, availableQuantity, request);
            case ADJUSTMENT -> calculateAdjustment(currentQuantity, availableQuantity, request);
        };
    }

    private long calculateEntry(
            long currentQuantity,
            CreateInventoryMovementRequest request
    ) {
        validateNoAdjustmentDirection(request);

        return addQuantity(currentQuantity, request.quantity());
    }

    private long calculateExit(
            long currentQuantity,
            long availableQuantity,
            CreateInventoryMovementRequest request
    ) {
        validateNoAdjustmentDirection(request);
        validateAvailableQuantity(availableQuantity, request.quantity());

        return currentQuantity - request.quantity();
    }

    private long calculateAdjustment(
            long currentQuantity,
            long availableQuantity,
            CreateInventoryMovementRequest request
    ) {
        InventoryAdjustmentDirection direction = request.adjustmentDirection();

        if (direction == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Adjustment direction is required"
            );
        }

        return switch (direction) {
            case INCREASE -> addQuantity(currentQuantity, request.quantity());
            case DECREASE -> {
                validateAvailableQuantity(availableQuantity, request.quantity());
                yield currentQuantity - request.quantity();
            }
        };
    }

    private long addQuantity(long currentQuantity, long quantity) {
        try {
            return Math.addExact(currentQuantity, quantity);
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inventory quantity exceeds the supported limit"
            );
        }
    }

    private void validateQuantity(long quantity) {
        if (quantity <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Movement quantity must be positive"
            );
        }
    }

    private void validateAvailableQuantity(long availableQuantity, long requestedQuantity) {
        if (requestedQuantity > availableQuantity) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient available inventory"
            );
        }
    }

    private void validateNoAdjustmentDirection(CreateInventoryMovementRequest request) {
        if (request.adjustmentDirection() != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Adjustment direction is only allowed for ADJUSTMENT movements"
            );
        }
    }

    private InventoryItem findInventoryItem(UUID productId) {
        return inventoryItemRepository.findByProductId(productId)
                .orElseThrow(() -> new InventoryItemNotFoundException(productId));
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

    private InventoryMovementResponse toMovementResponse(InventoryMovement movement) {
        return new InventoryMovementResponse(
                movement.getId(),
                movement.getProductId(),
                movement.getType(),
                movement.getAdjustmentDirection(),
                movement.getQuantity(),
                movement.getPreviousQuantityOnHand(),
                movement.getNewQuantityOnHand(),
                movement.getReason(),
                movement.getCreatedAt()
        );
    }
}
