package dev.commerceflow.cart_service.mapper;

import dev.commerceflow.cart_service.dto.CartItemResponse;
import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.entity.CartItem;
import dev.commerceflow.cart_service.repository.CartItemRepository;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CartResponseMapper {

    private final CartItemRepository cartItemRepository;

    public CartResponseMapper(
            CartItemRepository cartItemRepository
    ) {
        this.cartItemRepository = cartItemRepository;
    }

    public CartResponse toResponse(Cart cart) {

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
                item.getProductSku(),
                item.getProductName(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLastKnownQuantityAvailable(),
                item.getInventoryCheckedAt(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}