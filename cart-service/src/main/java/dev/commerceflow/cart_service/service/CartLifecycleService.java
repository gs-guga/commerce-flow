package dev.commerceflow.cart_service.service;

import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.enums.CartStatus;
import dev.commerceflow.cart_service.exception.ActiveCartNotFoundException;
import dev.commerceflow.cart_service.exception.EmptyCartCannotBeCompletedException;
import dev.commerceflow.cart_service.mapper.CartResponseMapper;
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
    private final CartResponseMapper cartResponseMapper;

    public CartLifecycleService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            CartResponseMapper cartResponseMapper
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.cartResponseMapper = cartResponseMapper;
    }

    @Transactional
    public CartOperationResult createOrGetActiveCart(UUID userId) {

        int inserted = cartRepository.createActiveCartIfAbsent(userId);

        Cart cart = cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        ).orElseThrow(ActiveCartNotFoundException::new);

        return new CartOperationResult(
                cartResponseMapper.toResponse(cart),
                inserted == 1
        );
    }

    @Transactional(readOnly = true)
    public CartResponse getActiveCart(UUID userId) {

        Cart cart = cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        ).orElseThrow(ActiveCartNotFoundException::new);

        return cartResponseMapper.toResponse(cart);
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

        return cartResponseMapper.toResponse(completedCart);
    }

    @Transactional(readOnly = true)
    public List<CartResponse> getCompletedCarts(UUID userId) {

        return cartRepository
                .findAllByUserIdAndStatusOrderByUpdatedAtDesc(
                        userId,
                        CartStatus.COMPLETED
                )
                .stream()
                .map(cartResponseMapper::toResponse)
                .toList();
    }
}
