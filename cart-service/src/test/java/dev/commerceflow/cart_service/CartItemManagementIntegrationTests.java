package dev.commerceflow.cart_service;

import dev.commerceflow.cart_service.client.CatalogProductClient;
import dev.commerceflow.cart_service.client.CatalogProductResponse;
import dev.commerceflow.cart_service.client.InventoryAvailabilityClient;
import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.entity.CartItem;
import dev.commerceflow.cart_service.enums.CartStatus;
import dev.commerceflow.cart_service.exception.CatalogProductNotFoundException;
import dev.commerceflow.cart_service.repository.CartItemRepository;
import dev.commerceflow.cart_service.repository.CartRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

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

    @MockitoBean
    private InventoryAvailabilityClient inventoryAvailabilityClient;

    @MockitoBean
    private CatalogProductClient catalogProductClient;

    @BeforeEach
    void configureCatalogMock() {

        lenient()
                .when(catalogProductClient.getProduct(any(UUID.class)))
                .thenAnswer(invocation -> {

                    UUID productId = invocation.getArgument(0);

                    return new CatalogProductResponse(
                            productId,
                            "CF-TEST-001",
                            "Produto de Teste",
                            new BigDecimal("29.90"),
                            true
                    );
                });
        lenient()
                .when(inventoryAvailabilityClient.getAvailableQuantity(
                        any(UUID.class),
                        anyString()
                ))
                .thenReturn(100L);
    }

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
                .andExpect(jsonPath("$.items[0].productSku")
                        .value("CF-TEST-001"))
                .andExpect(jsonPath("$.items[0].productName")
                        .value("Produto de Teste"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(29.90))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].lastKnownQuantityAvailable").value(100))
                .andExpect(jsonPath("$.items[0].inventoryCheckedAt").isNotEmpty());

        CartItem savedItem = cartItemRepository
                .findByCart_IdAndProductId(cart.getId(), productId)
                .orElseThrow();

        assertEquals("CF-TEST-001", savedItem.getProductSku());
        assertEquals("Produto de Teste", savedItem.getProductName());
        assertEquals(new BigDecimal("29.90"), savedItem.getUnitPrice());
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
    void shouldRefreshProductSnapshotWhenAddingSameProductAgain()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        when(catalogProductClient.getProduct(productId))
                .thenReturn(new CatalogProductResponse(
                        productId,
                        "CF-OLD-001",
                        "Nome Antigo",
                        new BigDecimal("29.90"),
                        true
                ))
                .thenReturn(new CatalogProductResponse(
                        productId,
                        "CF-NEW-001",
                        "Nome Atualizado",
                        new BigDecimal("34.90"),
                        true
                ));

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 1)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items[0].productSku")
                        .value("CF-NEW-001"))
                .andExpect(jsonPath("$.items[0].productName")
                        .value("Nome Atualizado"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(34.90));

        CartItem item = cartItemRepository
                .findByCart_IdAndProductId(cart.getId(), productId)
                .orElseThrow();

        assertEquals(3, item.getQuantity());
        assertEquals("CF-NEW-001", item.getProductSku());
        assertEquals("Nome Atualizado", item.getProductName());
        assertEquals(new BigDecimal("34.90"), item.getUnitPrice());
    }

    @Test
    void shouldReturnNotFoundWhenCatalogProductDoesNotExist()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        when(catalogProductClient.getProduct(productId))
                .thenThrow(
                        new CatalogProductNotFoundException(productId)
                );

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 1)))
                .andExpect(status().isNotFound());

        assertTrue(
                cartItemRepository
                        .findAllByCart_IdOrderByCreatedAtAsc(cart.getId())
                        .isEmpty()
        );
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

        assertTrue(cartItemRepository.findAll().isEmpty());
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

    @Test
    void shouldRejectAddingQuantityAboveAvailableStock()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        when(inventoryAvailabilityClient.getAvailableQuantity(
                eq(productId),
                anyString()
        )).thenReturn(2L);

        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 3)))
                .andExpect(status().isConflict());

        assertTrue(
                cartItemRepository
                        .findAllByCart_IdOrderByCreatedAtAsc(cart.getId())
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectAddingWhenCombinedQuantityExceedsAvailableStock()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        // Primeira inclusão: 2 unidades.
        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 2)))
                .andExpect(status().isOk());

        // Agora o Inventory informa somente 3 unidades disponíveis.
        when(inventoryAvailabilityClient.getAvailableQuantity(
                eq(productId),
                anyString()
        )).thenReturn(3L);

        // 2 existentes + 2 novas = 4. A operação deve ser rejeitada.
        mockMvc.perform(post("/api/cart/active/items")
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemRequest(productId, 2)))
                .andExpect(status().isConflict());

        CartItem persistedItem = cartItemRepository
                .findByCart_IdAndProductId(cart.getId(), productId)
                .orElseThrow();

        assertEquals(2, persistedItem.getQuantity());
    }

    @Test
    void shouldRejectUpdatingQuantityAboveAvailableStock()
            throws Exception {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = createActiveCart(userId);

        cartItemRepository.saveAndFlush(
                new CartItem(cart, productId, 2)
        );

        when(inventoryAvailabilityClient.getAvailableQuantity(
                eq(productId),
                anyString()
        )).thenReturn(3L);

        mockMvc.perform(put(
                        "/api/cart/active/items/{productId}",
                        productId
                )
                        .with(authenticatedAs(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "quantity": 4
                            }
                            """))
                .andExpect(status().isConflict());

        CartItem persistedItem = cartItemRepository
                .findByCart_IdAndProductId(cart.getId(), productId)
                .orElseThrow();

        assertEquals(2, persistedItem.getQuantity());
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