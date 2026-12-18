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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@CartIntegrationTest
@AutoConfigureMockMvc
@Transactional
class CartLifecycleIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Test
    void shouldCreateActiveCartForAuthenticatedUser() throws Exception {

        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void shouldReturnExistingActiveCartWhenCreateIsRequestedAgain()
            throws Exception {

        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isCreated());

        UUID firstCartId = cartRepository
                .findByUserIdAndStatus(userId, CartStatus.ACTIVE)
                .orElseThrow()
                .getId();

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(firstCartId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        List<Cart> activeCarts = cartRepository
                .findAllByUserIdAndStatusOrderByUpdatedAtDesc(
                        userId,
                        CartStatus.ACTIVE
                );

        assertEquals(1, activeCarts.size());
        assertEquals(firstCartId, activeCarts.getFirst().getId());
    }

    @Test
    void shouldKeepActiveCartsSeparatedBetweenUsers() throws Exception {

        UUID firstUserId = UUID.randomUUID();
        UUID secondUserId = UUID.randomUUID();

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(firstUserId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(secondUserId)))
                .andExpect(status().isCreated());

        Cart firstCart = cartRepository
                .findByUserIdAndStatus(firstUserId, CartStatus.ACTIVE)
                .orElseThrow();

        Cart secondCart = cartRepository
                .findByUserIdAndStatus(secondUserId, CartStatus.ACTIVE)
                .orElseThrow();

        assertNotEquals(firstCart.getId(), secondCart.getId());
        assertEquals(firstUserId, firstCart.getUserId());
        assertEquals(secondUserId, secondCart.getUserId());
    }

    @Test
    void shouldUseAuthenticatedUserIdInsteadOfRequestBodyUserId()
            throws Exception {

        UUID authenticatedUserId = UUID.randomUUID();
        UUID arbitraryUserId = UUID.randomUUID();

        String requestBody = """
                {
                    "userId": "%s"
                }
                """.formatted(arbitraryUserId);

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(authenticatedUserId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId")
                        .value(authenticatedUserId.toString()));

        assertTrue(
                cartRepository.findByUserIdAndStatus(
                        authenticatedUserId,
                        CartStatus.ACTIVE
                ).isPresent()
        );

        assertTrue(
                cartRepository.findByUserIdAndStatus(
                        arbitraryUserId,
                        CartStatus.ACTIVE
                ).isEmpty()
        );
    }

    @Test
    void shouldReturnActiveCartForAuthenticatedUser() throws Exception {

        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/cart/active")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void shouldReturnNotFoundWhenUserHasNoActiveCart() throws Exception {

        mockMvc.perform(get("/api/cart/active")
                        .with(authenticatedAs(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectCompletingAnEmptyCart() throws Exception {

        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/cart/active/complete")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isConflict());

        Cart cart = cartRepository
                .findByUserIdAndStatus(userId, CartStatus.ACTIVE)
                .orElseThrow();

        assertEquals(CartStatus.ACTIVE, cart.getStatus());
    }

    @Test
    void shouldCompleteCartAndAllowCreatingANewActiveCart()
            throws Exception {

        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isCreated());

        Cart originalCart = cartRepository
                .findByUserIdAndStatus(userId, CartStatus.ACTIVE)
                .orElseThrow();

        cartItemRepository.saveAndFlush(
                new CartItem(
                        originalCart,
                        UUID.randomUUID(),
                        2
                )
        );

        mockMvc.perform(post("/api/cart/active/complete")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.items.length()").value(1));

        Cart completedCart = cartRepository.findById(originalCart.getId())
                .orElseThrow();

        assertEquals(CartStatus.COMPLETED, completedCart.getStatus());

        mockMvc.perform(get("/api/cart/active")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/cart")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        Cart newActiveCart = cartRepository
                .findByUserIdAndStatus(userId, CartStatus.ACTIVE)
                .orElseThrow();

        assertNotEquals(originalCart.getId(), newActiveCart.getId());
    }

    @Test
    void shouldReturnCompletedCartHistoryForAuthenticatedUser()
            throws Exception {

        UUID userId = UUID.randomUUID();

        Cart cart = cartRepository.saveAndFlush(new Cart(userId));

        cartItemRepository.saveAndFlush(
                new CartItem(
                        cart,
                        UUID.randomUUID(),
                        1
                )
        );

        mockMvc.perform(post("/api/cart/active/complete")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/cart/completed")
                        .with(authenticatedAs(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(cart.getId().toString()))
                .andExpect(jsonPath("$[0].status").value("COMPLETED"));
    }

    @Test
    void shouldRejectCartRequestsWithoutAuthentication() throws Exception {

        mockMvc.perform(post("/api/cart"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/cart/active"))
                .andExpect(status().isUnauthorized());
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
