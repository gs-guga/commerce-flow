package dev.commerceflow.cart_service;

import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.entity.CartItem;
import dev.commerceflow.cart_service.repository.CartItemRepository;
import dev.commerceflow.cart_service.repository.CartRepository;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@CartIntegrationTest
@Transactional
class CartPersistenceIntegrationTests {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Test
    void shouldApplyAndValidateCartMigrations() {
        assertNotNull(flyway.info().current());

        assertEquals(
                flyway.info().all().length,
                flyway.info().applied().length
        );

        assertDoesNotThrow(flyway::validate);
    }

    @Test
    void shouldPersistCartAndCartItem() {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart savedCart = cartRepository.saveAndFlush(
                new Cart(userId)
        );

        CartItem savedItem = cartItemRepository.saveAndFlush(
                new CartItem(savedCart, productId, 2)
        );

        Cart foundCart = cartRepository.findById(savedCart.getId())
                .orElseThrow();

        CartItem foundItem = cartItemRepository
                .findByCart_IdAndProductId(savedCart.getId(), productId)
                .orElseThrow();

        assertEquals(userId, foundCart.getUserId());
        assertEquals(savedItem.getId(), foundItem.getId());
        assertEquals(productId, foundItem.getProductId());
        assertEquals(2, foundItem.getQuantity());
        assertEquals(savedCart.getId(), foundItem.getCart().getId());

        assertTrue(cartItemRepository.existsByCart_IdAndProductId(
                savedCart.getId(),
                productId
        ));
    }

    @Test
    void shouldEnforcePositiveQuantityAtDatabaseLevel() {
        Cart cart = cartRepository.saveAndFlush(
                new Cart(UUID.randomUUID())
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> insertCartItem(
                        cart.getId(),
                        UUID.randomUUID(),
                        0
                )
        );
    }

    @Test
    void shouldPreventDuplicateProductInSameCartAtDatabaseLevel() {
        Cart cart = cartRepository.saveAndFlush(
                new Cart(UUID.randomUUID())
        );

        UUID productId = UUID.randomUUID();

        cartItemRepository.saveAndFlush(
                new CartItem(cart, productId, 1)
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> insertCartItem(
                        cart.getId(),
                        productId,
                        3
                )
        );
    }

    @Test
    void shouldRejectCartItemWithoutExistingCartAtDatabaseLevel() {
        assertThrows(
                DataIntegrityViolationException.class,
                () -> insertCartItem(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        1
                )
        );
    }

    private void insertCartItem(
            UUID cartId,
            UUID productId,
            int quantity
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO cart_items (
                    cart_id,
                    product_id,
                    quantity
                )
                VALUES (?, ?, ?)
                """,
                cartId,
                productId,
                quantity
        );
    }
}