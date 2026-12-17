package dev.commerceflow.inventory_service.controller;

import dev.commerceflow.inventory_service.dto.*;
import dev.commerceflow.inventory_service.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/{productId}")
    public InventoryItemResponse findByProductId(
            @PathVariable UUID productId
    ) {
        return inventoryService.findByProductId(productId);
    }

    @GetMapping
    public Page<InventoryItemResponse> findAll(
            @PageableDefault(
                    size = 20,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        return inventoryService.findAll(pageable);
    }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryItemResponse createInventoryItem(
            @Valid @RequestBody CreateInventoryItemRequest request
    ) {
        return inventoryService.createInventoryItem(request);
    }

    @GetMapping("/{productId}/movements")
    public Page<InventoryMovementResponse> findMovements(
            @PathVariable UUID productId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return inventoryService.findMovements(productId, pageable);
    }

    @PostMapping("/{productId}/movements")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryMovementResponse createMovement(
            @PathVariable UUID productId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateInventoryMovementRequest request
    ) {
        return inventoryService.createMovement(
                productId,
                request,
                idempotencyKey
        );
    }

    @PostMapping("/reservations/{reservationId}/release")
    public InventoryReservationResponse releaseReservation(
            @PathVariable UUID reservationId
    ) {
        return inventoryService.releaseReservation(reservationId);
    }

    @PostMapping("/{productId}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryReservationResponse createReservation(
            @PathVariable UUID productId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateInventoryReservationRequest request
    ) {
        return inventoryService.createReservation(
                productId,
                request,
                idempotencyKey
        );
    }
}