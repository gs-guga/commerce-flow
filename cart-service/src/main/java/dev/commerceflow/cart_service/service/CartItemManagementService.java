package dev.commerceflow.cart_service.service;

import dev.commerceflow.cart_service.client.CatalogProductClient;
import dev.commerceflow.cart_service.client.CatalogProductResponse;
import dev.commerceflow.cart_service.dto.AddCartItemRequest;
import dev.commerceflow.cart_service.dto.CartResponse;
import dev.commerceflow.cart_service.dto.UpdateCartItemRequest;
import dev.commerceflow.cart_service.entity.Cart;
import dev.commerceflow.cart_service.entity.CartItem;
import dev.commerceflow.cart_service.enums.CartStatus;
import dev.commerceflow.cart_service.exception.ActiveCartNotFoundException;
import dev.commerceflow.cart_service.exception.CartItemNotFoundException;
import dev.commerceflow.cart_service.exception.CartQuantityLimitExceededException;
import dev.commerceflow.cart_service.mapper.CartResponseMapper;
import dev.commerceflow.cart_service.repository.CartItemRepository;
import dev.commerceflow.cart_service.repository.CartRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CartItemManagementService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final CartResponseMapper cartResponseMapper;
    private final CatalogProductClient catalogProductClient;

    public CartItemManagementService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            CartResponseMapper cartResponseMapper,
            CatalogProductClient catalogProductClient
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.cartResponseMapper = cartResponseMapper;
        this.catalogProductClient = catalogProductClient;
    }

    @Transactional
    public CartResponse addItem(
            UUID userId,
            AddCartItemRequest request
    ) {
        // Preserva o comportamento de 404 quando o usuário não possui
        // carrinho ativo, sem chamar o Catalog desnecessariamente.
        cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        ).orElseThrow(ActiveCartNotFoundException::new);

        // Consulta os dados atuais do produto antes de persistir o item.
        CatalogProductResponse product =
                catalogProductClient.getProduct(request.productId());

        Cart cart = findActiveCartForUpdate(userId);

        CartItem item = cartItemRepository
                .findByCart_IdAndProductId(
                        cart.getId(),
                        product.id()
                )
                .orElse(null);

        if (item == null) {

            item = new CartItem(
                    cart,
                    product.id(),
                    product.sku(),
                    product.name(),
                    product.price(),
                    request.quantity()
            );

        } else {

            if (request.quantity() > Integer.MAX_VALUE - item.getQuantity()) {
                throw new CartQuantityLimitExceededException();
            }

            item.updateProductSnapshot(
                    product.sku(),
                    product.name(),
                    product.price()
            );

            item.increaseQuantity(request.quantity());
        }

        cartItemRepository.saveAndFlush(item);

        return cartResponseMapper.toResponse(cart);
    }

    @Transactional
    public CartResponse updateItemQuantity(
            UUID userId,
            UUID productId,
            UpdateCartItemRequest request
    ) {
        Cart cart = findActiveCartForUpdate(userId);

        CartItem item = findCartItem(cart.getId(), productId);

        item.updateQuantity(request.quantity());

        cartItemRepository.saveAndFlush(item);

        return cartResponseMapper.toResponse(cart);
    }

    @Transactional
    public CartResponse removeItem(
            UUID userId,
            UUID productId
    ) {
        Cart cart = findActiveCartForUpdate(userId);

        CartItem item = findCartItem(cart.getId(), productId);

        cartItemRepository.delete(item);
        cartItemRepository.flush();

        return cartResponseMapper.toResponse(cart);
    }

    @Transactional
    public CartResponse clearItems(UUID userId) {

        Cart cart = findActiveCartForUpdate(userId);

        List<CartItem> items =
                cartItemRepository
                        .findAllByCart_IdOrderByCreatedAtAsc(cart.getId());

        cartItemRepository.deleteAll(items);
        cartItemRepository.flush();

        return cartResponseMapper.toResponse(cart);
    }

    private Cart findActiveCartForUpdate(UUID userId) {

        return cartRepository.findByUserIdAndStatusForUpdate(
                userId,
                CartStatus.ACTIVE
        ).orElseThrow(ActiveCartNotFoundException::new);
    }

    private CartItem findCartItem(
            UUID cartId,
            UUID productId
    ) {
        return cartItemRepository
                .findByCart_IdAndProductId(cartId, productId)
                .orElseThrow(CartItemNotFoundException::new);
    }
}
