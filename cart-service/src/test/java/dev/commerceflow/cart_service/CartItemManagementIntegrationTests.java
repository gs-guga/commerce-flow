package dev.commerceflow.cart_service;

import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.entity.CartItem;
import dev.commerceflow.cart_service.enums.CartStatus;
import dev.commerceflow.cart_service.repository.CartItemRepository;
import dev.commerceflow.cart_service.repository.CartRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@CartIntegrationTest
@AutoConfigureMockMvc
@Transactional
class CartItemManagementIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Test
    void shouldAddItemToActiveCart() throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(cart.getId().toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].productId")
                        .value(productId.toString()))
                .andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void shouldIncreaseQuantityWhenSameProductIsAddedAgain()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 2)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(5));

        List<CartItem> items =
                cartItemRepository.findAllByCart_IdOrderByCreatedAtAsc(
                        cart.getId()
                );

        assertEquals(1, items.size());
        assertEquals(5, items.getFirst().getQuantity());
    }

    @Test
    void shouldKeepDifferentProductsInSeparateLines()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID firstProductId = UUID.randomUUID();
        UUID secondProductId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(firstProductId, 1)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(secondProductId, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));

        List<CartItem> items =
                cartItemRepository.findAllByCart_IdOrderByCreatedAtAsc(
                        cart.getId()
                );

        assertEquals(2, items.size());
    }

    @Test
    void shouldUpdateExistingItemQuantity() throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        cartItemRepository.saveAndFlush(
                new CartItem(cart, productId, 2)
        );

        mockMvc.perform(put(
                        "/api/cart/active/items/{productId}",
                        productId
                )
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 7
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(7));

        CartItem updatedItem = cartItemRepository
                .findByCart_IdAndProductId(cart.getId(), productId)
                .orElseThrow();

        assertEquals(7, updatedItem.getQuantity());
    }

    @Test
    void shouldRejectZeroAndNegativeQuantities() throws Exception {

        UUID userId = UUID.randomUUID();

        createActiveCart(userId);

        UUID productId = UUID.randomUUID();

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 0)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, -2)))
                .andExpect(status().isBadRequest());

        assertTrue(
                cartItemRepository.findAll().isEmpty()
        );
    }

    @Test
    void shouldReturnNotFoundWhenUpdatingNonExistingItem()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        createActiveCart(userId);

        mockMvc.perform(put(
                        "/api/cart/active/items/{productId}",
                        productId
                )
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "quantity": 5
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRemoveOnlyRequestedItem() throws Exception {

        UUID userId = UUID.randomUUID();
        UUID firstProductId = UUID.randomUUID();
        UUID secondProductId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        cartItemRepository.saveAndFlush(
                new CartItem(cart, firstProductId, 2)
        );

        cartItemRepository.saveAndFlush(
                new CartItem(cart, secondProductId, 3)
        );

        mockMvc.perform(delete(
                        "/api/cart/active/items/{productId}",
                        firstProductId
                )
                        .with(authenticatedAs(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].productId")
                        .value(secondProductId.toString()));

        List<CartItem> remainingItems =
                cartItemRepository.findAllByCart_IdOrderByCreatedAtAsc(
                        cart.getId()
                );

        assertEquals(1, remainingItems.size());
        assertEquals(secondProductId, remainingItems.getFirst().getProductId());
    }

    @Test
    void shouldReturnNotFoundWhenRemovingNonExistingItem()
            throws Exception {

        UUID userId = UUID.randomUUID();

        createActiveCart(userId);

        mockMvc.perform(delete(
                        "/api/cart/active/items/{productId}",
                        UUID.randomUUID()
                )
                        .with(authenticatedAs(userId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldClearAllItemsAndKeepCartActive() throws Exception {

        UUID userId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        cartItemRepository.saveAndFlush(
                new CartItem(cart, UUID.randomUUID(), 2)
        );

        cartItemRepository.saveAndFlush(
                new CartItem(cart, UUID.randomUUID(), 3)
        );

        mockMvc.perform(delete("/api/cart/active/items")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        List<CartItem> remainingItems =
                cartItemRepository.findAllByCart_IdOrderByCreatedAtAsc(
                        cart.getId()
                );

        assertTrue(remainingItems.isEmpty());

        Cart persistedCart = cartRepository.findById(cart.getId())
                .orElseThrow();

        assertEquals(CartStatus.ACTIVE, persistedCart.getStatus());
    }

    @Test
    void shouldReturnNotFoundWhenAddingItemWithoutActiveCart()
            throws Exception {

        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(UUID.randomUUID(), 1)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotAllowUserToModifyAnotherUsersCart()
            throws Exception {

        UUID ownerId = UUID.randomUUID();
        UUID anotherUserId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart ownerCart = createActiveCart(ownerId);

        cartItemRepository.saveAndFlush(
                new CartItem(ownerCart, productId, 2)
        );

        mockMvc.perform(delete(
                        "/api/cart/active/items/{productId}",
                        productId
                )
                        .with(authenticatedAs(anotherUserId)))
                .andExpect(status().isNotFound());

        CartItem unchangedItem = cartItemRepository
                .findByCart_IdAndProductId(ownerCart.getId(), productId)
                .orElseThrow();

        assertEquals(2, unchangedItem.getQuantity());
    }

    @Test
    void shouldNotModifyItemsFromCompletedCart()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        cartItemRepository.saveAndFlush(
                new CartItem(cart, productId, 2)
        );

        cart.complete();
        cartRepository.saveAndFlush(cart);

        mockMvc.perform(delete(
                        "/api/cart/active/items/{productId}",
                        productId
                )
                        .with(authenticatedAs(userId)))
                .andExpect(status().isNotFound());

        assertTrue(
                cartItemRepository.findByCart_IdAndProductId(
                        cart.getId(),
                        productId
                ).isPresent()
        );
    }

    @Test
    void shouldRejectItemManagementWithoutAuthentication()
            throws Exception {

        mockMvc.perform(post("/api/cart/active/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(UUID.randomUUID(), 1)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/cart/active/items"))
                .andExpect(status().isUnauthorized());
    }

    private Cart createActiveCart(UUID userId) {

        return cartRepository.saveAndFlush(
                new Cart(userId)
        );
    }

    private String addItemRequest(UUID productId, int quantity) {

        return """
                {
                    "productId": "%s",
                    "quantity": %d
                }
                """.formatted(productId, quantity);
    }

    private RequestPostProcessor authenticatedAs(UUID userId) {

        return jwt()
                .jwt(jwt -> jwt
                        .claim("userId", userId.toString())
                        .claim("role", "CUSTOMER")
                )
                .authorities(
                        new SimpleGrantedAuthority("ROLE_CUSTOMER")
                );
    }
}