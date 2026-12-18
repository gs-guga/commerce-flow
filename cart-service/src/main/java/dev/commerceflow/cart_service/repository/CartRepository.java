package dev.commerceflow.cart_service.repository;

import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.enums.CartStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CartRepository extends JpaRepository<Cart, UUID> {

    Optional<Cart> findByUserIdAndStatus(
            UUID userId,
            CartStatus status
    );

    List<Cart> findAllByUserIdAndStatusOrderByUpdatedAtDesc(
            UUID userId,
            CartStatus status
    );

    @Modifying
    @Query(
            value = """
                    INSERT INTO carts (user_id, status)
                    VALUES (:userId, 'ACTIVE')
                    ON CONFLICT (user_id) WHERE status = 'ACTIVE'
                    DO NOTHING
                    """,
            nativeQuery = true
    )
    int createActiveCartIfAbsent(
            @Param("userId") UUID userId
    );
}