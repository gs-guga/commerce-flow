package dev.commerceflow.cart_service.service;

import dev.commerceflow.cart_service.dto.CartItemResponse;
import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.entity.CartItem;
import dev.commerceflow.cart_service.enums.CartStatus;
import dev.commerceflow.cart_service.exception.ActiveCartNotFoundException;
import dev.commerceflow.cart_service.exception.EmptyCartCannotBeCompletedException;
import dev.commerceflow.cart_service.repository.CartItemRepository;
import dev.commerceflow.cart_service.repository.CartRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CartLifecycleService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;

    public CartLifecycleService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
    }

    @Transactional
    public CartOperationResult createOrGetActiveCart(UUID userId) {

        int inserted = cartRepository.createActiveCartIfAbsent(userId);

        Cart cart = cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        ).orElseThrow(ActiveCartNotFoundException::new);

        return new CartOperationResult(
                toResponse(cart),
                inserted == 1
        );
    }

    @Transactional(readOnly = true)
    public CartResponse getActiveCart(UUID userId) {

        Cart cart = cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        ).orElseThrow(ActiveCartNotFoundException::new);

        return toResponse(cart);
    }

    @Transactional
    public CartResponse completeActiveCart(UUID userId) {

        Cart cart = cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        ).orElseThrow(ActiveCartNotFoundException::new);

        if (!cartItemRepository.existsByCart_Id(cart.getId())) {
            throw new EmptyCartCannotBeCompletedException();
        }

        cart.complete();

        Cart completedCart = cartRepository.saveAndFlush(cart);

        return toResponse(completedCart);
    }

    @Transactional(readOnly = true)
    public List<CartResponse> getCompletedCarts(UUID userId) {

        return cartRepository
                .findAllByUserIdAndStatusOrderByUpdatedAtDesc(
                        userId,
                        CartStatus.COMPLETED
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private CartResponse toResponse(Cart cart) {

        List<CartItemResponse> items =
                cartItemRepository
                        .findAllByCart_IdOrderByCreatedAtAsc(cart.getId())
                        .stream()
                        .map(this::toItemResponse)
                        .toList();

        return new CartResponse(
                cart.getId(),
                cart.getUserId(),
                cart.getStatus(),
                items,
                cart.getCreatedAt(),
                cart.getUpdatedAt()
        );
    }

    private CartItemResponse toItemResponse(CartItem item) {

        return new CartItemResponse(
                item.getId(),
                item.getProductId(),
                item.getQuantity(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
