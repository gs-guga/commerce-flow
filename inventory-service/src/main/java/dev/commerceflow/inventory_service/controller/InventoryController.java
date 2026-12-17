package dev.commerceflow.inventory_service.controller;

import dev.commerceflow.inventory_service.dto.*;
import dev.commerceflow.inventory_service.service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springdoc.core.annotations.ParameterObject;

import java.util.UUID;

@RestController
@RequestMapping("/api/inventory")
@Tag(
        name = "Inventory",
        description = "Inventory, stock movements and reservations management."
)
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/{productId}")
    @Operation(
            summary = "Get inventory by product",
            description = "Returns stock quantities for a product. CUSTOMER and ADMIN."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventory found.",
                    content = @Content(
                            schema = @Schema(implementation = InventoryItemResponse.class)
                    )
            ),
            @ApiResponse(responseCode = "404", description = "Inventory not found."),
            @ApiResponse(responseCode = "401", description = "Authentication required.")
    })
    public InventoryItemResponse findByProductId(
            @PathVariable UUID productId
    ) {
        return inventoryService.findByProductId(productId);
    }

    @GetMapping
    @Operation(
            summary = "List inventory",
            description = "Returns a paginated inventory list. CUSTOMER and ADMIN."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Inventory page returned."
    )
    public Page<InventoryItemResponse> findAll(
            @ParameterObject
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
    @Operation(
            summary = "Create inventory item",
            description = "Creates an inventory record for an existing catalog product. ADMIN only."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Inventory created."),
            @ApiResponse(responseCode = "400", description = "Invalid request."),
            @ApiResponse(responseCode = "404", description = "Catalog product not found."),
            @ApiResponse(responseCode = "409", description = "Inventory already exists.")
    })
    public InventoryItemResponse createInventoryItem(
            @Valid @RequestBody CreateInventoryItemRequest request
    ) {
        return inventoryService.createInventoryItem(request);
    }

    @GetMapping("/{productId}/movements")
    @Operation(
            summary = "Get stock movement history",
            description = "Returns paginated stock movement history. ADMIN only."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Movement history returned."),
            @ApiResponse(responseCode = "404", description = "Inventory not found."),
            @ApiResponse(responseCode = "403", description = "ADMIN role required.")
    })
    public Page<InventoryMovementResponse> findMovements(
            @PathVariable UUID productId,

            @ParameterObject
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return inventoryService.findMovements(productId, pageable);
    }

    @PostMapping("/{productId}/movements")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Create stock movement",
            description = """
                    Registers an ENTRY, EXIT or ADJUSTMENT movement.
                    The operation is idempotent for the same product and key.
                    ADMIN only.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Movement created."),
            @ApiResponse(responseCode = "400", description = "Invalid movement request."),
            @ApiResponse(responseCode = "404", description = "Product or inventory not found."),
            @ApiResponse(responseCode = "409", description = "Insufficient stock or idempotency conflict."),
            @ApiResponse(responseCode = "503", description = "Catalog Service unavailable.")
    })
    public InventoryMovementResponse createMovement(
            @PathVariable UUID productId,

            @Parameter(
                    name = "Idempotency-Key",
                    description = "Unique key used to prevent duplicate movements.",
                    required = true,
                    in = ParameterIn.HEADER,
                    example = "movement-2026-001"
            )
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
    @Operation(
            summary = "Release inventory reservation",
            description = """
                Releases an active reservation and returns its quantity
                to the available inventory.

                If the reservation has already expired, its status
                remains EXPIRED and its quantity is not released twice.

                ADMIN only.
                """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reservation released or already expired."),
            @ApiResponse(responseCode = "404", description = "Reservation not found."),
            @ApiResponse(responseCode = "409", description = "Invalid reservation state."),
            @ApiResponse(responseCode = "403", description = "ADMIN role required.")
    })
    public InventoryReservationResponse releaseReservation(
            @PathVariable UUID reservationId
    ) {
        return inventoryService.releaseReservation(reservationId);
    }

    @PostMapping("/{productId}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Create inventory reservation",
            description = """
                Reserves available stock for a product.

                CUSTOMER and ADMIN.

                Reservations expire automatically after the configured
                TTL, which defaults to 15 minutes.

                Expired reservations return their reserved quantity
                to available inventory.

                Repeated requests using the same Idempotency-Key
                and payload return the existing reservation.
                """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Reservation created or reused."),
            @ApiResponse(responseCode = "400", description = "Invalid reservation request."),
            @ApiResponse(responseCode = "404", description = "Product or inventory not found."),
            @ApiResponse(responseCode = "409", description = "Insufficient stock or idempotency conflict."),
            @ApiResponse(responseCode = "503", description = "Catalog Service unavailable.")
    })
    public InventoryReservationResponse createReservation(
            @PathVariable UUID productId,

            @Parameter(
                    name = "Idempotency-Key",
                    description = "Unique key used to prevent duplicate reservations.",
                    required = true,
                    in = ParameterIn.HEADER,
                    example = "reservation-2026-001"
            )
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