package dev.commerceflow.cart_service.service;

import dev.commerceflow.cart_service.dto.AddCartItemRequest;
import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.dto.UpdateCartItemRequest;
import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.entity.CartItem;
import dev.commerceflow.cart_service.enums.CartStatus;
import dev.commerceflow.cart_service.exception.ActiveCartNotFoundException;
import dev.commerceflow.cart_service.exception.CartItemNotFoundException;
import dev.commerceflow.cart_service.exception.CartQuantityLimitExceededException;
import dev.commerceflow.cart_service.mapper.CartResponseMapper;
import dev.commerceflow.cart_service.repository.CartItemRepository;
import dev.commerceflow.cart_service.repository.CartRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CartItemManagementService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final CartResponseMapper cartResponseMapper;

    public CartItemManagementService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            CartResponseMapper cartResponseMapper
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.cartResponseMapper = cartResponseMapper;
    }

    @Transactional
    public CartResponse addItem(
            UUID userId,
            AddCartItemRequest request
    ) {
        Cart cart = findActiveCartForUpdate(userId);

        CartItem item = cartItemRepository
                .findByCart_IdAndProductId(
                        cart.getId(),
                        request.productId()
                )
                .orElse(null);

        if (item == null) {
            item = new CartItem(
                    cart,
                    request.productId(),
                    request.quantity()
            );
        } else {
            if (request.quantity() > Integer.MAX_VALUE - item.getQuantity()) {
                throw new CartQuantityLimitExceededException();
            }

            item.increaseQuantity(request.quantity());
        }

        cartItemRepository.saveAndFlush(item);

        return cartResponseMapper.toResponse(cart);
    }

    @Transactional
    public CartResponse updateItemQuantity(
            UUID userId,
            UUID productId,
            UpdateCartItemRequest request
    ) {
        Cart cart = findActiveCartForUpdate(userId);

        CartItem item = findCartItem(cart.getId(), productId);

        item.updateQuantity(request.quantity());

        cartItemRepository.saveAndFlush(item);

        return cartResponseMapper.toResponse(cart);
    }

    @Transactional
    public CartResponse removeItem(
            UUID userId,
            UUID productId
    ) {
        Cart cart = findActiveCartForUpdate(userId);

        CartItem item = findCartItem(cart.getId(), productId);

        cartItemRepository.delete(item);
        cartItemRepository.flush();

        return cartResponseMapper.toResponse(cart);
    }

    @Transactional
    public CartResponse clearItems(UUID userId) {

        Cart cart = findActiveCartForUpdate(userId);

        List<CartItem> items =
                cartItemRepository
                        .findAllByCart_IdOrderByCreatedAtAsc(cart.getId());

        cartItemRepository.deleteAll(items);
        cartItemRepository.flush();

        return cartResponseMapper.toResponse(cart);
    }

    private Cart findActiveCartForUpdate(UUID userId) {

        return cartRepository.findByUserIdAndStatusForUpdate(
                userId,
                CartStatus.ACTIVE
        ).orElseThrow(ActiveCartNotFoundException::new);
    }

    private CartItem findCartItem(
            UUID cartId,
            UUID productId
    ) {
        return cartItemRepository
                .findByCart_IdAndProductId(cartId, productId)
                .orElseThrow(CartItemNotFoundException::new);
    }
}
