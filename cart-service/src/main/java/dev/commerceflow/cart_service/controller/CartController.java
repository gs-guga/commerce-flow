package dev.commerceflow.cart_service.controller;

import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.exception.InvalidUserIdentityException;
import dev.commerceflow.cart_service.service.CartLifecycleService;
import dev.commerceflow.cart_service.service.CartOperationResult;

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

    public CartController(CartLifecycleService cartLifecycleService) {
        this.cartLifecycleService = cartLifecycleService;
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