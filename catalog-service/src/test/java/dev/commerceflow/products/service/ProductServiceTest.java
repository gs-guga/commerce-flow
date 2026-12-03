package dev.commerceflow.products.service;

import dev.commerceflow.products.exception.ProductAlreadyExistsException;
import dev.commerceflow.products.exception.ProductNotFoundException;
import dev.commerceflow.products.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import dev.commerceflow.products.dto.CreateProductRequest;
import dev.commerceflow.products.dto.ProductResponse;
import dev.commerceflow.products.entity.Product;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import dev.commerceflow.products.dto.UpdateProductRequest;


class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void shouldCreateProductSuccessfully() {
        // Arrange
        CreateProductRequest request = new CreateProductRequest(
                "NOTEBOOK-002",
                "Notebook Lenovo",
                "Notebook com 16GB RAM",
                new BigDecimal("3999.90")
        );

        Product savedProduct = new Product();
        savedProduct.setId(UUID.randomUUID());
        savedProduct.setSku(request.sku());
        savedProduct.setName(request.name());
        savedProduct.setDescription(request.description());
        savedProduct.setPrice(request.price());

        when(productRepository.existsBySku(request.sku()))
                .thenReturn(false);

        when(productRepository.save(any(Product.class)))
                .thenReturn(savedProduct);

        // Act
        ProductResponse response = productService.create(request);

        // Assert
        assertNotNull(response);
        assertEquals("NOTEBOOK-002", response.sku());
        assertEquals("Notebook Lenovo", response.name());
        assertEquals(new BigDecimal("3999.90"), response.price());

        verify(productRepository, times(1)).save(any(Product.class));
    }

    @Test
    void shouldReturnAllProducts() {
        // Arrange
        Product product = new Product();
        product.setId(UUID.randomUUID());
        product.setSku("MOUSE-001");
        product.setName("Mouse Gamer");
        product.setDescription("Mouse RGB");
        product.setPrice(new BigDecimal("199.90"));

        Pageable pageable = PageRequest.of(0, 10);

        when(productRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(product), pageable, 1));

        // Act
        Page<ProductResponse> response = productService.findAll(pageable);

        // Assert
        assertEquals(1, response.getTotalElements());
        assertEquals("MOUSE-001", response.getContent().get(0).sku());
        assertEquals("Mouse Gamer", response.getContent().get(0).name());

        verify(productRepository, times(1)).findAll(pageable);
    }

    @Test
    void shouldFindProductById() {
        // Arrange
        UUID id = UUID.randomUUID();

        Product product = new Product();
        product.setId(id);
        product.setSku("KEYBOARD-001");
        product.setName("Teclado Mecânico");
        product.setPrice(new BigDecimal("299.90"));

        when(productRepository.findById(id))
                .thenReturn(Optional.of(product));

        // Act
        ProductResponse response = productService.findById(id);

        // Assert
        assertNotNull(response);
        assertEquals(id, response.id());
        assertEquals("KEYBOARD-001", response.sku());
        assertEquals("Teclado Mecânico", response.name());

        verify(productRepository, times(1)).findById(id);
    }

    @Test
    void shouldThrowExceptionWhenProductDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(productRepository.findById(id))
                .thenReturn(Optional.empty());

        // Act + Assert
        assertThrows(
                ProductNotFoundException.class,
                () -> productService.findById(id)
        );

        verify(productRepository, times(1)).findById(id);
    }
    @Test
    void shouldDeleteProductSuccessfully() {
        // Arrange
        UUID id = UUID.randomUUID();

        Product product = new Product();
        product.setId(id);
        product.setSku("MOUSE-002");
        product.setName("Mouse Sem Fio");
        product.setPrice(new BigDecimal("149.90"));

        when(productRepository.findById(id))
                .thenReturn(Optional.of(product));

        // Act
        productService.delete(id);

        // Assert
        verify(productRepository, times(1)).findById(id);
        verify(productRepository, times(1)).delete(product);
    }
    @Test
    void shouldThrowExceptionWhenDeletingNonExistingProduct() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(productRepository.findById(id))
                .thenReturn(Optional.empty());

        // Act + Assert
        assertThrows(
                ProductNotFoundException.class,
                () -> productService.delete(id)
        );

        verify(productRepository, times(1)).findById(id);
        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void shouldThrowExceptionWhenSkuAlreadyExists() {
        CreateProductRequest request = new CreateProductRequest(
                "MOUSE-001",
                "Mouse Gamer",
                "Mouse RGB",
                new BigDecimal("199.90")
        );

        when(productRepository.existsBySku(request.sku()))
                .thenReturn(true);

        assertThrows(
                ProductAlreadyExistsException.class,
                () -> productService.create(request)
        );

        verify(productRepository, times(1))
                .existsBySku(request.sku());

        verify(productRepository, never()).save(any(Product.class));
    }
    @Test
    void shouldUpdateProductSuccessfully() {
        UUID id = UUID.randomUUID();

        Product product = new Product();
        product.setId(id);
        product.setSku("MOUSE-001");
        product.setName("Mouse Gamer");
        product.setDescription("Mouse antigo");
        product.setPrice(new BigDecimal("199.90"));
        product.setActive(true);

        UpdateProductRequest request = new UpdateProductRequest(
                "MOUSE-002",
                "Mouse Gamer Atualizado",
                "Mouse novo",
                new BigDecimal("249.90")
        );

        when(productRepository.findById(id))
                .thenReturn(Optional.of(product));

        when(productRepository.existsBySku(request.sku()))
                .thenReturn(false);

        when(productRepository.save(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = productService.update(id, request);

        assertEquals("MOUSE-002", response.sku());
        assertEquals("Mouse Gamer Atualizado", response.name());
        assertEquals("Mouse novo", response.description());
        assertEquals(new BigDecimal("249.90"), response.price());

        verify(productRepository).save(product);
    }
    @Test
    void shouldThrowExceptionWhenUpdatingNonExistentProduct() {
        UUID id = UUID.randomUUID();

        UpdateProductRequest request = new UpdateProductRequest(
                "MOUSE-002",
                "Mouse Gamer",
                "Mouse RGB",
                new BigDecimal("249.90")
        );

        when(productRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThrows(
                ProductNotFoundException.class,
                () -> productService.update(id, request)
        );

        verify(productRepository, never()).save(any(Product.class));
    }
    @Test
    void shouldThrowExceptionWhenUpdatingWithExistingSku() {
        UUID id = UUID.randomUUID();

        Product product = new Product();
        product.setId(id);
        product.setSku("MOUSE-001");

        UpdateProductRequest request = new UpdateProductRequest(
                "TECLADO-001",
                "Mouse Gamer",
                "Mouse RGB",
                new BigDecimal("249.90")
        );

        when(productRepository.findById(id))
                .thenReturn(Optional.of(product));

        when(productRepository.existsBySku(request.sku()))
                .thenReturn(true);

        assertThrows(
                ProductAlreadyExistsException.class,
                () -> productService.update(id, request)
        );

        verify(productRepository, never()).save(any(Product.class));
    }
    @Test
    void shouldUpdateProductKeepingSameSku() {
        UUID id = UUID.randomUUID();

        Product product = new Product();
        product.setId(id);
        product.setSku("MOUSE-001");
        product.setName("Mouse Antigo");
        product.setDescription("Descrição antiga");
        product.setPrice(new BigDecimal("199.90"));
        product.setActive(true);

        UpdateProductRequest request = new UpdateProductRequest(
                "MOUSE-001",
                "Mouse Atualizado",
                "Descrição nova",
                new BigDecimal("249.90")
        );

        when(productRepository.findById(id))
                .thenReturn(Optional.of(product));

        when(productRepository.save(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = productService.update(id, request);

        assertEquals("MOUSE-001", response.sku());
        assertEquals("Mouse Atualizado", response.name());

        verify(productRepository, never()).existsBySku(request.sku());
        verify(productRepository).save(product);
    }
}
