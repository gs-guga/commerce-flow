
package dev.commerceflow.cart_service;

import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.enums.CartStatus;
import dev.commerceflow.cart_service.exception.ActiveCartNotFoundException;
import dev.commerceflow.cart_service.exception.EmptyCartCannotBeCompletedException;
import dev.commerceflow.cart_service.mapper.CartResponseMapper;
import dev.commerceflow.cart_service.repository.CartItemRepository;
import dev.commerceflow.cart_service.repository.CartRepository;
import dev.commerceflow.cart_service.service.CartLifecycleService;
import dev.commerceflow.cart_service.service.CartOperationResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CartLifecycleServiceTests {

    private CartRepository cartRepository;
    private CartItemRepository cartItemRepository;
    private CartResponseMapper cartResponseMapper;

    private CartLifecycleService service;

    @BeforeEach
    void setUp() {
        cartRepository = mock(CartRepository.class);
        cartItemRepository = mock(CartItemRepository.class);
        cartResponseMapper = mock(CartResponseMapper.class);

        service = new CartLifecycleService(
                cartRepository,
                cartItemRepository,
                cartResponseMapper
        );
    }

    @Test
    void shouldCreateNewActiveCart() {

        UUID userId = UUID.randomUUID();
        Cart cart = new Cart(userId);

        CartResponse response = response(cart, CartStatus.ACTIVE);

        when(cartRepository.createActiveCartIfAbsent(userId))
                .thenReturn(1);

        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartResponseMapper.toResponse(cart))
                .thenReturn(response);

        CartOperationResult result =
                service.createOrGetActiveCart(userId);

        assertTrue(result.created());
        assertSame(response, result.cart());

        verify(cartRepository).createActiveCartIfAbsent(userId);
    }

    @Test
    void shouldReturnExistingActiveCartWithoutCreatingAnotherOne() {

        UUID userId = UUID.randomUUID();
        Cart cart = new Cart(userId);

        CartResponse response = response(cart, CartStatus.ACTIVE);

        when(cartRepository.createActiveCartIfAbsent(userId))
                .thenReturn(0);

        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartResponseMapper.toResponse(cart))
                .thenReturn(response);

        CartOperationResult result =
                service.createOrGetActiveCart(userId);

        assertFalse(result.created());
        assertSame(response, result.cart());

        verify(cartRepository).createActiveCartIfAbsent(userId);
    }

    @Test
    void shouldReturnActiveCart() {

        UUID userId = UUID.randomUUID();
        Cart cart = new Cart(userId);

        CartResponse response = response(cart, CartStatus.ACTIVE);

        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartResponseMapper.toResponse(cart))
                .thenReturn(response);

        CartResponse result = service.getActiveCart(userId);

        assertSame(response, result);
        verify(cartResponseMapper).toResponse(cart);
    }

    @Test
    void shouldThrowWhenActiveCartDoesNotExist() {

        UUID userId = UUID.randomUUID();

        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.empty());

        assertThrows(
                ActiveCartNotFoundException.class,
                () -> service.getActiveCart(userId)
        );

        verifyNoInteractions(cartResponseMapper);
    }

    @Test
    void shouldRejectCompletingAnEmptyCart() {

        UUID userId = UUID.randomUUID();
        Cart cart = new Cart(userId);

        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartItemRepository.existsByCart_Id(cart.getId()))
                .thenReturn(false);

        assertThrows(
                EmptyCartCannotBeCompletedException.class,
                () -> service.completeActiveCart(userId)
        );

        assertEquals(CartStatus.ACTIVE, cart.getStatus());

        verify(cartRepository, never()).saveAndFlush(any(Cart.class));
    }

    @Test
    void shouldCompleteCartWhenItContainsItems() {

        UUID userId = UUID.randomUUID();
        Cart cart = new Cart(userId);

        CartResponse response = response(
                cart,
                CartStatus.COMPLETED
        );

        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartItemRepository.existsByCart_Id(cart.getId()))
                .thenReturn(true);

        when(cartRepository.saveAndFlush(cart))
                .thenReturn(cart);

        when(cartResponseMapper.toResponse(cart))
                .thenReturn(response);

        CartResponse result = service.completeActiveCart(userId);

        assertEquals(CartStatus.COMPLETED, cart.getStatus());
        assertSame(response, result);

        verify(cartRepository).saveAndFlush(cart);
    }

    @Test
    void shouldReturnCompletedCartHistory() {

        UUID userId = UUID.randomUUID();

        Cart firstCart = new Cart(userId);
        Cart secondCart = new Cart(userId);

        firstCart.complete();
        secondCart.complete();

        CartResponse firstResponse = response(
                firstCart,
                CartStatus.COMPLETED
        );

        CartResponse secondResponse = response(
                secondCart,
                CartStatus.COMPLETED
        );

        when(cartRepository
                .findAllByUserIdAndStatusOrderByUpdatedAtDesc(
                        userId,
                        CartStatus.COMPLETED
                ))
                .thenReturn(List.of(firstCart, secondCart));

        when(cartResponseMapper.toResponse(firstCart))
                .thenReturn(firstResponse);

        when(cartResponseMapper.toResponse(secondCart))
                .thenReturn(secondResponse);

        List<CartResponse> result =
                service.getCompletedCarts(userId);

        assertEquals(2, result.size());
        assertSame(firstResponse, result.get(0));
        assertSame(secondResponse, result.get(1));
    }

    private CartResponse response(
            Cart cart,
            CartStatus status
    ) {
        Instant now = Instant.now();

        return new CartResponse(
                cart.getId(),
                cart.getUserId(),
                status,
                List.of(),
                now,
                now
        );
    }
}
