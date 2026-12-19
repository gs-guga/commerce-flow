package dev.commerceflow.cart_service.controller;

import dev.commerceflow.cart_service.dto.AddCartItemRequest;
import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.dto.UpdateCartItemRequest;
import dev.commerceflow.cart_service.exception.InvalidUserIdentityException;
import dev.commerceflow.cart_service.service.CartItemManagementService;
import dev.commerceflow.cart_service.service.CartLifecycleService;
import dev.commerceflow.cart_service.service.CartOperationResult;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartLifecycleService cartLifecycleService;
    private final CartItemManagementService cartItemManagementService;

    public CartController(
            CartLifecycleService cartLifecycleService,
            CartItemManagementService cartItemManagementService
    ) {
        this.cartLifecycleService = cartLifecycleService;
        this.cartItemManagementService = cartItemManagementService;
    }

    @PostMapping
    public ResponseEntity<CartResponse> createOrGetActiveCart(
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        CartOperationResult result =
                cartLifecycleService.createOrGetActiveCart(userId);

        HttpStatus status = result.created()
                ? HttpStatus.CREATED
                : HttpStatus.OK;

        return ResponseEntity.status(status).body(result.cart());
    }

    @GetMapping("/active")
    public ResponseEntity<CartResponse> getActiveCart(
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartLifecycleService.getActiveCart(userId)
        );
    }

    @PostMapping("/active/complete")
    public ResponseEntity<CartResponse> completeActiveCart(
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartLifecycleService.completeActiveCart(userId)
        );
    }

    @GetMapping("/completed")
    public ResponseEntity<List<CartResponse>> getCompletedCarts(
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartLifecycleService.getCompletedCarts(userId)
        );
    }

    @PostMapping("/active/items")
    public ResponseEntity<CartResponse> addItem(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AddCartItemRequest request
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartItemManagementService.addItem(
                        userId,
                        request,
                        jwt.getTokenValue()
                )
        );
    }

    @PutMapping("/active/items/{productId}")
    public ResponseEntity<CartResponse> updateItemQuantity(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID productId,
            @Valid @RequestBody UpdateCartItemRequest request
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartItemManagementService.updateItemQuantity(
                        userId,
                        productId,
                        request,
                        jwt.getTokenValue()
                )
        );
    }

    @DeleteMapping("/active/items/{productId}")
    public ResponseEntity<CartResponse> removeItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID productId
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartItemManagementService.removeItem(
                        userId,
                        productId
                )
        );
    }

    @DeleteMapping("/active/items")
    public ResponseEntity<CartResponse> clearItems(
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartItemManagementService.clearItems(userId)
        );
    }

    private UUID getAuthenticatedUserId(Jwt jwt) {

        if (jwt == null) {
            throw new InvalidUserIdentityException();
        }

        String userId = jwt.getClaimAsString("userId");

        if (userId == null || userId.isBlank()) {
            throw new InvalidUserIdentityException();
        }

        try {
            return UUID.fromString(userId);
        } catch (IllegalArgumentException exception) {
            throw new InvalidUserIdentityException();
        }
    }
}