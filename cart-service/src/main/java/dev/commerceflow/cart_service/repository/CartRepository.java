package dev.commerceflow.cart_service.repository;

import dev.commerceflow.cart_service.entity.Cart;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CartRepository extends JpaRepository<Cart, UUID> {

    List<Cart> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
}