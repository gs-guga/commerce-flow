package dev.commerceflow.inventory_service.service;

import dev.commerceflow.inventory_service.dto.*;
import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.entity.InventoryMovement;
import dev.commerceflow.inventory_service.entity.InventoryReservation;
import dev.commerceflow.inventory_service.enums.InventoryAdjustmentDirection;
import dev.commerceflow.inventory_service.client.CatalogProductClient;
import dev.commerceflow.inventory_service.exception.InventoryItemNotFoundException;
import dev.commerceflow.inventory_service.exception.InventoryReservationNotFoundException;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryMovementRepository;
import dev.commerceflow.inventory_service.repository.InventoryReservationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import dev.commerceflow.inventory_service.exception.InsufficientInventoryException;
import dev.commerceflow.inventory_service.exception.InvalidReservationException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import java.time.Duration;
import java.time.Instant;
import dev.commerceflow.inventory_service.messaging.InventoryDomainEventRecorder;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class InventoryService {

    private final InventoryDomainEventRecorder domainEventRecorder;
    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final InventoryReservationRepository inventoryReservationRepository;
    private final CatalogProductClient catalogProductClient;


    @Value("${inventory.reservations.ttl:PT15M}")
    private Duration reservationTtl = Duration.ofMinutes(15);


    @Autowired
    public InventoryService(
            InventoryItemRepository inventoryItemRepository,
            InventoryMovementRepository inventoryMovementRepository,
            InventoryReservationRepository inventoryReservationRepository,
            CatalogProductClient catalogProductClient,
            InventoryDomainEventRecorder domainEventRecorder
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.inventoryMovementRepository = inventoryMovementRepository;
        this.inventoryReservationRepository = inventoryReservationRepository;
        this.catalogProductClient = catalogProductClient;
        this.domainEventRecorder = domainEventRecorder != null
                ? domainEventRecorder
                : InventoryDomainEventRecorder.noOp();
    }

    public InventoryService(
            InventoryItemRepository inventoryItemRepository,
            InventoryMovementRepository inventoryMovementRepository,
            InventoryReservationRepository inventoryReservationRepository,
            CatalogProductClient catalogProductClient
    ) {
        this(
                inventoryItemRepository,
                inventoryMovementRepository,
                inventoryReservationRepository,
                catalogProductClient,
                InventoryDomainEventRecorder.noOp()
        );
    }


    @Transactional
    public InventoryItemResponse createInventoryItem(CreateInventoryItemRequest request) {

        catalogProductClient.validateProductExists(request.productId());

        if (inventoryItemRepository.existsByProductId(request.productId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inventory already exists for this product"
            );
        }

        InventoryItem inventoryItem = new InventoryItem(
                request.productId(),
                request.quantityOnHand(),
                0
        );

        InventoryItem savedItem = inventoryItemRepository.saveAndFlush(inventoryItem);


        return toResponse(savedItem);
    }

    @Transactional(readOnly = true)
    public InventoryItemResponse findByProductId(UUID productId) {
        return toResponse(findInventoryItem(productId));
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
        return createMovement(
                productId,
                request,
                UUID.randomUUID().toString()
        );
    }

    @Transactional
    public InventoryMovementResponse createMovement(
            UUID productId,
            CreateInventoryMovementRequest request,
            String idempotencyKey
    ) {
        validateIdempotencyKey(idempotencyKey);
        validateQuantity(request.quantity());

        InventoryMovement existingMovement = inventoryMovementRepository
                .findByProductIdAndIdempotencyKey(productId, idempotencyKey)
                .orElse(null);

        if (existingMovement != null) {
            boolean sameRequest =
                    existingMovement.getType() == request.type()
                            && existingMovement.getAdjustmentDirection() == request.adjustmentDirection()
                            && existingMovement.getQuantity() == request.quantity()
                            && Objects.equals(
                            existingMovement.getReason(),
                            request.reason()
                    );

            if (!sameRequest) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key was already used with a different request"
                );
            }

            return toMovementResponse(existingMovement);
        }

        catalogProductClient.validateProductExists(productId);

        InventoryItem inventoryItem = findInventoryItemForUpdate(productId);

        Optional<InventoryMovement> movementAfterLock =
                inventoryMovementRepository.findByProductIdAndIdempotencyKey(
                        productId,
                        idempotencyKey
                );

        if (movementAfterLock.isPresent()) {
            InventoryMovement existing = movementAfterLock.get();

            boolean samePayload =
                    existing.getType() == request.type()
                            && existing.getAdjustmentDirection() == request.adjustmentDirection()
                            && existing.getQuantity() == request.quantity()
                            && Objects.equals(existing.getReason(), request.reason());

            if (!samePayload) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key already used with a different payload"
                );
            }

            return toMovementResponse(existing);
        }

        long quantityBefore = inventoryItem.getQuantityOnHand();
        long quantityAfter;

        switch (request.type()) {
            case ENTRY -> quantityAfter = Math.addExact(
                    quantityBefore,
                    request.quantity()
            );

            case EXIT -> {
                if (inventoryItem.getQuantityAvailable() < request.quantity()) {
                    throw new InsufficientInventoryException();
                }

                quantityAfter = Math.subtractExact(
                        quantityBefore,
                        request.quantity()
                );
            }

            case ADJUSTMENT -> {
                if (request.adjustmentDirection() == null) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Adjustment direction is required"
                    );
                }

                quantityAfter = switch (request.adjustmentDirection()) {
                    case INCREASE -> Math.addExact(
                            quantityBefore,
                            request.quantity()
                    );
                    case DECREASE -> {
                        if (inventoryItem.getQuantityAvailable() < request.quantity()) {
                            throw new InsufficientInventoryException();
                        }

                        yield Math.subtractExact(
                                quantityBefore,
                                request.quantity()
                        );
                    }
                };
            }

            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported inventory movement type"
            );
        }

        inventoryItem.updateQuantities(
                quantityAfter,
                inventoryItem.getQuantityReserved()
        );

        InventoryMovement movement = new InventoryMovement(
                productId,
                request.type(),
                request.adjustmentDirection(),
                request.quantity(),
                quantityBefore,
                quantityAfter,
                request.reason(),
                idempotencyKey
        );

        inventoryMovementRepository.save(movement);

        return toMovementResponse(movement);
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

    @Transactional
    public InventoryReservationResponse createReservation(
            UUID productId,
            CreateInventoryReservationRequest request
    ) {
        return createReservation(
                productId,
                request,
                UUID.randomUUID().toString()
        );
    }

    @Transactional
    public InventoryReservationResponse createReservation(
            UUID productId,
            CreateInventoryReservationRequest request,
            String idempotencyKey
    ) {
        validateIdempotencyKey(idempotencyKey);
        validateReservationQuantity(request.quantity());

        InventoryReservation existingReservation = inventoryReservationRepository
                .findByProductIdAndIdempotencyKey(productId, idempotencyKey)
                .orElse(null);

        if (existingReservation != null) {
            if (existingReservation.getQuantity() != request.quantity()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key was already used with a different request"
                );
            }

            return toReservationResponse(existingReservation);
        }

        catalogProductClient.validateProductExists(productId);

        InventoryItem inventoryItem = findInventoryItemForUpdate(productId);
        InventoryReservation reservationAfterLock =
                inventoryReservationRepository
                        .findByProductIdAndIdempotencyKey(productId, idempotencyKey)
                        .orElse(null);

        if (reservationAfterLock != null) {
            if (reservationAfterLock.getQuantity() != request.quantity()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key was already used with a different request"
                );
            }

            return toReservationResponse(reservationAfterLock);
        }

        long requestedQuantity = request.quantity();
        long availableQuantity = inventoryItem.getQuantityAvailable();

        if (requestedQuantity > availableQuantity) {
            throw new InsufficientInventoryException();
        }

        long newReservedQuantity;

        try {
            newReservedQuantity = Math.addExact(
                    inventoryItem.getQuantityReserved(),
                    requestedQuantity
            );
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Reserved inventory quantity exceeds the supported limit"
            );
        }

        inventoryItem.updateQuantities(
                inventoryItem.getQuantityOnHand(),
                newReservedQuantity
        );

        inventoryItemRepository.saveAndFlush(inventoryItem);

        InventoryReservation reservation = new InventoryReservation(
                productId,
                requestedQuantity,
                idempotencyKey,
                Instant.now().plus(reservationTtl)
        );

        InventoryReservation savedReservation =
                inventoryReservationRepository.saveAndFlush(reservation);

        domainEventRecorder.reservationCreated(savedReservation);

        return toReservationResponse(savedReservation);
    }

    @Transactional
    public InventoryReservationResponse releaseReservation(UUID reservationId) {

        InventoryReservation reservation = inventoryReservationRepository
                .findByIdForUpdate(reservationId)
                .orElseThrow(() ->
                        new InventoryReservationNotFoundException(reservationId)
                );

        /*
         * Reservas RELEASED ou EXPIRED não alteram novamente o estoque
         * e não geram eventos duplicados.
         */
        if (!reservation.isActive()) {
            return toReservationResponse(reservation);
        }

        InventoryItem inventoryItem =
                findInventoryItemForUpdate(reservation.getProductId());

        /*
         * Caso o prazo já tenha terminado, registra EXPIRED.
         * Caso contrário, registra RELEASED.
         */
        boolean expired = reservation.expire(Instant.now());

        if (!expired) {
            reservation.release();
        }

        long reservedQuantity = inventoryItem.getQuantityReserved();
        long reservationQuantity = reservation.getQuantity();

        if (reservationQuantity > reservedQuantity) {
            throw new InvalidReservationException();
        }

        inventoryItem.updateQuantities(
                inventoryItem.getQuantityOnHand(),
                reservedQuantity - reservationQuantity
        );

        inventoryItemRepository.saveAndFlush(inventoryItem);

        InventoryReservation savedReservation =
                inventoryReservationRepository.saveAndFlush(reservation);

        if (expired) {
            domainEventRecorder.reservationExpired(savedReservation);
        } else {
            domainEventRecorder.reservationReleased(savedReservation);
        }

        return toReservationResponse(savedReservation);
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
        InventoryAdjustmentDirection direction =
                request.adjustmentDirection();

        if (direction == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Adjustment direction is required"
            );
        }

        return switch (direction) {
            case INCREASE -> addQuantity(currentQuantity, request.quantity());
            case DECREASE -> {
                validateAvailableQuantity(
                        availableQuantity,
                        request.quantity()
                );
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

    private void validateReservationQuantity(Long quantity) {
        if (quantity == null || quantity <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reservation quantity must be positive"
            );
        }
    }

    private void validateAvailableQuantity(
            long availableQuantity,
            long requestedQuantity
    ) {
        if (requestedQuantity > availableQuantity) {
            throw new InsufficientInventoryException();
        }
    }

    private void validateNoAdjustmentDirection(
            CreateInventoryMovementRequest request
    ) {
        if (request.adjustmentDirection() != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Adjustment direction is only allowed for ADJUSTMENT movements"
            );
        }
    }

    private InventoryItem findInventoryItem(UUID productId) {
        return inventoryItemRepository.findByProductId(productId)
                .orElseThrow(() ->
                        new InventoryItemNotFoundException(productId)
                );
    }

    private InventoryItem findInventoryItemForUpdate(UUID productId) {
        return inventoryItemRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() ->
                        new InventoryItemNotFoundException(productId)
                );
    }

    private void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must contain between 1 and 100 characters"
            );
        }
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

    private InventoryMovementResponse toMovementResponse(
            InventoryMovement movement
    ) {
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

    private InventoryReservationResponse toReservationResponse(
            InventoryReservation reservation
    ) {
        return new InventoryReservationResponse(
                reservation.getId(),
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getCreatedAt(),
                reservation.getUpdatedAt(),
                reservation.getExpiresAt()
        );
    }

}


