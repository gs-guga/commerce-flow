
package dev.commerceflow.cart_service.controller;

import dev.commerceflow.cart_service.dto.AddCartItemRequest;
import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.dto.UpdateCartItemRequest;
import dev.commerceflow.cart_service.exception.InvalidUserIdentityException;
import dev.commerceflow.cart_service.service.CartItemManagementService;
import dev.commerceflow.cart_service.service.CartLifecycleService;
import dev.commerceflow.cart_service.service.CartOperationResult;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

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
@Tag(
        name = "Cart",
        description = "Operations for managing authenticated users' carts."
)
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
    @Operation(
            summary = "Create or retrieve active cart",
            description = "Creates an active cart for the authenticated user. "
                    + "Returns the existing active cart when one already exists."
    )
    public ResponseEntity<CartResponse> createOrGetActiveCart(
            @Parameter(hidden = true)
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
    @Operation(
            summary = "Get active cart",
            description = "Returns the active cart belonging to the authenticated user."
    )
    public ResponseEntity<CartResponse> getActiveCart(
            @Parameter(hidden = true)
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartLifecycleService.getActiveCart(userId)
        );
    }

    @PostMapping("/active/complete")
    @Operation(
            summary = "Complete active cart",
            description = "Completes the authenticated user's active cart. "
                    + "An empty cart cannot be completed."
    )
    public ResponseEntity<CartResponse> completeActiveCart(
            @Parameter(hidden = true)
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartLifecycleService.completeActiveCart(userId)
        );
    }

    @GetMapping("/completed")
    @Operation(
            summary = "Get completed carts",
            description = "Returns the completed cart history of the authenticated user."
    )
    public ResponseEntity<List<CartResponse>> getCompletedCarts(
            @Parameter(hidden = true)
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = getAuthenticatedUserId(jwt);

        return ResponseEntity.ok(
                cartLifecycleService.getCompletedCarts(userId)
        );
    }

    @PostMapping("/active/items")
    @Operation(
            summary = "Add item to active cart",
            description = "Adds a product to the active cart after checking "
                    + "the product in Catalog and its available stock in Inventory."
    )
    public ResponseEntity<CartResponse> addItem(
            @Parameter(hidden = true)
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
    @Operation(
            summary = "Update item quantity",
            description = "Changes the quantity of an existing product "
                    + "after checking available stock."
    )
    public ResponseEntity<CartResponse> updateItemQuantity(
            @Parameter(hidden = true)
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
    @Operation(
            summary = "Remove item from active cart",
            description = "Removes the specified product from the authenticated user's active cart."
    )
    public ResponseEntity<CartResponse> removeItem(
            @Parameter(hidden = true)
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
    @Operation(
            summary = "Clear active cart items",
            description = "Removes all items from the authenticated user's active cart."
    )
    public ResponseEntity<CartResponse> clearItems(
            @Parameter(hidden = true)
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
