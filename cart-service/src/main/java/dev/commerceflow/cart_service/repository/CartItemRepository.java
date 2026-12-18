package dev.commerceflow.cart_service.repository;

import dev.commerceflow.cart_service.entity.CartItem;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CartItemRepository
        extends JpaRepository<CartItem, UUID> {

    List<CartItem> findAllByCart_IdOrderByCreatedAtAsc(UUID cartId);

    Optional<CartItem> findByCart_IdAndProductId(
            UUID cartId,
            UUID productId
    );

    boolean existsByCart_IdAndProductId(
            UUID cartId,
            UUID productId
    );

    boolean existsByCart_Id(UUID cartId);
}