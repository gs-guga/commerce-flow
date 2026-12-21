
package dev.commerceflow.cart_service;

import dev.commerceflow.cart_service.client.CatalogProductClient;
import dev.commerceflow.cart_service.client.CatalogProductResponse;
import dev.commerceflow.cart_service.client.InventoryAvailabilityClient;
import dev.commerceflow.cart_service.dto.AddCartItemRequest;
import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.dto.UpdateCartItemRequest;
import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.entity.CartItem;
import dev.commerceflow.cart_service.enums.CartStatus;
import dev.commerceflow.cart_service.exception.CartItemNotFoundException;
import dev.commerceflow.cart_service.exception.CartQuantityLimitExceededException;
import dev.commerceflow.cart_service.exception.InsufficientCartStockException;
import dev.commerceflow.cart_service.mapper.CartResponseMapper;
import dev.commerceflow.cart_service.repository.CartItemRepository;
import dev.commerceflow.cart_service.repository.CartRepository;
import dev.commerceflow.cart_service.service.CartItemManagementService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CartItemManagementServiceTests {

    private CartRepository cartRepository;
    private CartItemRepository cartItemRepository;
    private CartResponseMapper cartResponseMapper;
    private CatalogProductClient catalogProductClient;
    private InventoryAvailabilityClient inventoryAvailabilityClient;

    private CartItemManagementService service;

    private static final String ACCESS_TOKEN = "test-access-token";

    @BeforeEach
    void setUp() {

        cartRepository = mock(CartRepository.class);
        cartItemRepository = mock(CartItemRepository.class);
        cartResponseMapper = mock(CartResponseMapper.class);
        catalogProductClient = mock(CatalogProductClient.class);
        inventoryAvailabilityClient =
                mock(InventoryAvailabilityClient.class);

        service = new CartItemManagementService(
                cartRepository,
                cartItemRepository,
                cartResponseMapper,
                catalogProductClient,
                inventoryAvailabilityClient
        );
    }

    @Test
    void shouldAddNewItemUsingCatalogAndInventorySnapshots() {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = new Cart(userId);

        CatalogProductResponse product = product(productId);

        CartResponse response = response(cart);

        stubActiveCart(userId, cart);

        when(catalogProductClient.getProduct(productId))
                .thenReturn(product);

        when(inventoryAvailabilityClient.getAvailableQuantity(
                productId,
                ACCESS_TOKEN
        )).thenReturn(10L);

        when(cartItemRepository.findByCart_IdAndProductId(
                cart.getId(),
                productId
        )).thenReturn(Optional.empty());

        when(cartItemRepository.saveAndFlush(any(CartItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(cartResponseMapper.toResponse(cart))
                .thenReturn(response);

        CartResponse result = service.addItem(
                userId,
                new AddCartItemRequest(productId, 3),
                ACCESS_TOKEN
        );

        ArgumentCaptor<CartItem> captor =
                ArgumentCaptor.forClass(CartItem.class);

        verify(cartItemRepository).saveAndFlush(captor.capture());

        CartItem savedItem = captor.getValue();

        assertSame(response, result);
        assertEquals(productId, savedItem.getProductId());
        assertEquals("CF-UNIT-001", savedItem.getProductSku());
        assertEquals("Produto Unitário", savedItem.getProductName());
        assertEquals(new BigDecimal("19.90"), savedItem.getUnitPrice());
        assertEquals(3, savedItem.getQuantity());
        assertEquals(10L, savedItem.getLastKnownQuantityAvailable());
        assertNotNull(savedItem.getInventoryCheckedAt());

        verify(catalogProductClient).getProduct(productId);

        verify(inventoryAvailabilityClient)
                .getAvailableQuantity(productId, ACCESS_TOKEN);
    }

    @Test
    void shouldIncreaseExistingQuantityAndRefreshProductSnapshot() {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = new Cart(userId);

        CartItem existingItem = new CartItem(
                cart,
                productId,
                "CF-OLD-001",
                "Nome Antigo",
                new BigDecimal("15.00"),
                2
        );

        CatalogProductResponse updatedProduct = new CatalogProductResponse(
                productId,
                "CF-NEW-001",
                "Nome Atualizado",
                new BigDecimal("19.90"),
                true
        );

        stubActiveCart(userId, cart);

        when(catalogProductClient.getProduct(productId))
                .thenReturn(updatedProduct);

        when(inventoryAvailabilityClient.getAvailableQuantity(
                productId,
                ACCESS_TOKEN
        )).thenReturn(10L);

        when(cartItemRepository.findByCart_IdAndProductId(
                cart.getId(),
                productId
        )).thenReturn(Optional.of(existingItem));

        when(cartItemRepository.saveAndFlush(existingItem))
                .thenReturn(existingItem);

        CartResponse expectedResponse = response(cart);

        when(cartResponseMapper.toResponse(cart))
                .thenReturn(expectedResponse);

        CartResponse result = service.addItem(
                userId,
                new AddCartItemRequest(productId, 3),
                ACCESS_TOKEN
        );

        assertSame(expectedResponse, result);
        assertEquals(5, existingItem.getQuantity());
        assertEquals("CF-NEW-001", existingItem.getProductSku());
        assertEquals("Nome Atualizado", existingItem.getProductName());
        assertEquals(
                new BigDecimal("19.90"),
                existingItem.getUnitPrice()
        );
        assertEquals(10L, existingItem.getLastKnownQuantityAvailable());

        verify(cartItemRepository).saveAndFlush(existingItem);
    }

    @Test
    void shouldRejectAddingItemWhenStockIsInsufficient() {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = new Cart(userId);

        stubActiveCart(userId, cart);

        when(catalogProductClient.getProduct(productId))
                .thenReturn(product(productId));

        when(inventoryAvailabilityClient.getAvailableQuantity(
                productId,
                ACCESS_TOKEN
        )).thenReturn(1L);

        when(cartItemRepository.findByCart_IdAndProductId(
                cart.getId(),
                productId
        )).thenReturn(Optional.empty());

        assertThrows(
                InsufficientCartStockException.class,
                () -> service.addItem(
                        userId,
                        new AddCartItemRequest(productId, 2),
                        ACCESS_TOKEN
                )
        );

        verify(cartItemRepository, never())
                .saveAndFlush(any(CartItem.class));

        verifyNoInteractions(cartResponseMapper);
    }

    @Test
    void shouldRejectResultingQuantityAboveIntegerLimit() {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = new Cart(userId);

        CartItem existingItem = new CartItem(
                cart,
                productId,
                "CF-UNIT-001",
                "Produto Unitário",
                new BigDecimal("19.90"),
                Integer.MAX_VALUE
        );

        stubActiveCart(userId, cart);

        when(catalogProductClient.getProduct(productId))
                .thenReturn(product(productId));

        when(inventoryAvailabilityClient.getAvailableQuantity(
                productId,
                ACCESS_TOKEN
        )).thenReturn(Long.MAX_VALUE);

        when(cartItemRepository.findByCart_IdAndProductId(
                cart.getId(),
                productId
        )).thenReturn(Optional.of(existingItem));

        assertThrows(
                CartQuantityLimitExceededException.class,
                () -> service.addItem(
                        userId,
                        new AddCartItemRequest(productId, 1),
                        ACCESS_TOKEN
                )
        );

        verify(cartItemRepository, never())
                .saveAndFlush(any(CartItem.class));
    }

    @Test
    void shouldUpdateExistingItemQuantityAndInventorySnapshot() {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = new Cart(userId);
        CartItem existingItem = new CartItem(cart, productId, 2);

        stubActiveCart(userId, cart);

        when(cartItemRepository.findByCart_IdAndProductId(
                cart.getId(),
                productId
        )).thenReturn(Optional.of(existingItem));

        when(inventoryAvailabilityClient.getAvailableQuantity(
                productId,
                ACCESS_TOKEN
        )).thenReturn(8L);

        when(cartItemRepository.saveAndFlush(existingItem))
                .thenReturn(existingItem);

        CartResponse expectedResponse = response(cart);

        when(cartResponseMapper.toResponse(cart))
                .thenReturn(expectedResponse);

        CartResponse result = service.updateItemQuantity(
                userId,
                productId,
                new UpdateCartItemRequest(5),
                ACCESS_TOKEN
        );

        assertSame(expectedResponse, result);
        assertEquals(5, existingItem.getQuantity());
        assertEquals(8L, existingItem.getLastKnownQuantityAvailable());
        assertNotNull(existingItem.getInventoryCheckedAt());

        verify(inventoryAvailabilityClient)
                .getAvailableQuantity(productId, ACCESS_TOKEN);

        verify(cartItemRepository).saveAndFlush(existingItem);
    }

    @Test
    void shouldNotCallInventoryWhenUpdatingNonExistingItem() {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = new Cart(userId);

        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCart_IdAndProductId(
                cart.getId(),
                productId
        )).thenReturn(Optional.empty());

        assertThrows(
                CartItemNotFoundException.class,
                () -> service.updateItemQuantity(
                        userId,
                        productId,
                        new UpdateCartItemRequest(4),
                        ACCESS_TOKEN
                )
        );

        verifyNoInteractions(inventoryAvailabilityClient);

        verify(cartRepository, never())
                .findByUserIdAndStatusForUpdate(
                        userId,
                        CartStatus.ACTIVE
                );
    }

    @Test
    void shouldRemoveRequestedItem() {

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Cart cart = new Cart(userId);
        CartItem item = new CartItem(cart, productId, 2);

        when(cartRepository.findByUserIdAndStatusForUpdate(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCart_IdAndProductId(
                cart.getId(),
                productId
        )).thenReturn(Optional.of(item));

        CartResponse expectedResponse = response(cart);

        when(cartResponseMapper.toResponse(cart))
                .thenReturn(expectedResponse);

        CartResponse result = service.removeItem(userId, productId);

        assertSame(expectedResponse, result);

        verify(cartItemRepository).delete(item);
        verify(cartItemRepository).flush();
    }

    @Test
    void shouldClearAllItemsFromActiveCart() {

        UUID userId = UUID.randomUUID();
        UUID firstProductId = UUID.randomUUID();
        UUID secondProductId = UUID.randomUUID();

        Cart cart = new Cart(userId);

        List<CartItem> items = List.of(
                new CartItem(cart, firstProductId, 2),
                new CartItem(cart, secondProductId, 1)
        );

        when(cartRepository.findByUserIdAndStatusForUpdate(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartItemRepository
                .findAllByCart_IdOrderByCreatedAtAsc(cart.getId()))
                .thenReturn(items);

        CartResponse expectedResponse = response(cart);

        when(cartResponseMapper.toResponse(cart))
                .thenReturn(expectedResponse);

        CartResponse result = service.clearItems(userId);

        assertSame(expectedResponse, result);

        verify(cartItemRepository).deleteAll(items);
        verify(cartItemRepository).flush();
    }

    private void stubActiveCart(UUID userId, Cart cart) {

        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartRepository.findByUserIdAndStatusForUpdate(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));
    }

    private CatalogProductResponse product(UUID productId) {

        return new CatalogProductResponse(
                productId,
                "CF-UNIT-001",
                "Produto Unitário",
                new BigDecimal("19.90"),
                true
        );
    }

    private CartResponse response(Cart cart) {

        Instant now = Instant.now();

        return new CartResponse(
                cart.getId(),
                cart.getUserId(),
                cart.getStatus(),
                List.of(),
                now,
                now
        );
    }
}

