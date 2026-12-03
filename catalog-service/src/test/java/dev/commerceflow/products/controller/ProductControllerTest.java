package dev.commerceflow.products.controller;

import dev.commerceflow.products.dto.UpdateProductRequest;
import dev.commerceflow.products.exception.ProductAlreadyExistsException;
import dev.commerceflow.products.exception.ProductNotFoundException;
import dev.commerceflow.products.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import dev.commerceflow.products.dto.CreateProductRequest;
import dev.commerceflow.products.dto.ProductResponse;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldCreateProductSuccessfully() throws Exception {
        // Arrange
        CreateProductRequest request = new CreateProductRequest(
                "MONITOR-001",
                "Monitor LG",
                "Monitor Full HD",
                new BigDecimal("899.90")
        );

        ProductResponse response = new ProductResponse(
                UUID.randomUUID(),
                "MONITOR-001",
                "Monitor LG",
                "Monitor Full HD",
                new BigDecimal("899.90"),
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(productService.create(any(CreateProductRequest.class)))
                .thenReturn(response);

        // Act + Assert
        mockMvc.perform(post("/api/products")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("MONITOR-001"))
                .andExpect(jsonPath("$.name").value("Monitor LG"))
                .andExpect(jsonPath("$.price").value(899.90));
    }

    @Test
    void shouldReturnAllProducts() throws Exception {
        // Arrange
        ProductResponse product = new ProductResponse(
                UUID.randomUUID(),
                "MOUSE-001",
                "Mouse Gamer",
                "Mouse RGB",
                new BigDecimal("199.90"),
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        Pageable pageable = PageRequest.of(0, 10);

        Page<ProductResponse> productPage =
                new PageImpl<>(List.of(product), pageable, 1);

        when(productService.findAll(any(Pageable.class)))
                .thenReturn(productPage);

        // Act + Assert
        mockMvc.perform(get("/api/products")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].sku").value("MOUSE-001"))
                .andExpect(jsonPath("$.content[0].name").value("Mouse Gamer"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.number").value(0));
    }
    @Test
    void shouldReturnProductById() throws Exception {
        // Arrange
        UUID id = UUID.randomUUID();

        ProductResponse product = new ProductResponse(
                id,
                "KEYBOARD-001",
                "Teclado Mecânico",
                "Teclado RGB",
                new BigDecimal("299.90"),
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(productService.findById(id))
                .thenReturn(product);

        // Act + Assert
        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.sku").value("KEYBOARD-001"))
                .andExpect(jsonPath("$.name").value("Teclado Mecânico"));
    }
    @Test
    void shouldReturn404WhenProductDoesNotExist() throws Exception {
        // Arrange
        UUID id = UUID.randomUUID();

        when(productService.findById(id))
                .thenThrow(new ProductNotFoundException(id));

        // Act + Assert
        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Produto não encontrado"));
    }
    @Test
    void shouldReturn400WhenProductDataIsInvalid() throws Exception {
        // Arrange
        String invalidJson = """
            {
                "sku": "   ",
                "name": "",
                "description": "Produto inválido",
                "price": -10
            }
            """;

        // Act + Assert
        mockMvc.perform(post("/api/products")
                        .contentType("application/json")
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Erro de validação"));
    }
    @Test
    void shouldDeleteProductSuccessfully() throws Exception {
        // Arrange
        UUID id = UUID.randomUUID();

        doNothing().when(productService).delete(id);

        // Act + Assert
        mockMvc.perform(delete("/api/products/{id}", id))
                .andExpect(status().isNoContent());

        verify(productService, times(1)).delete(id);
    }
    @Test
    void shouldReturn404WhenDeletingNonExistingProduct() throws Exception {
        // Arrange
        UUID id = UUID.randomUUID();

        doThrow(new ProductNotFoundException(id))
                .when(productService).delete(id);

        // Act + Assert
        mockMvc.perform(delete("/api/products/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Produto não encontrado"));

        verify(productService, times(1)).delete(id);
    }
    @Test
    void shouldReturn409WhenProductSkuAlreadyExists() throws Exception {
        // Arrange
        CreateProductRequest request = new CreateProductRequest(
                "MOUSE-GAMER-001",
                "Mouse Gamer RGB",
                "Mouse gamer com iluminação RGB",
                new BigDecimal("199.90")
        );

        when(productService.create(any(CreateProductRequest.class)))
                .thenThrow(new DataIntegrityViolationException("SKU duplicado"));

        // Act + Assert
        mockMvc.perform(post("/api/products")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito de dados"));
    }
    @Test
    void shouldReturn409WhenProductAlreadyExists() throws Exception {
        CreateProductRequest request = new CreateProductRequest(
                "MOUSE-GAMER-001",
                "Mouse Gamer RGB",
                "Mouse gamer com iluminação RGB",
                new BigDecimal("199.90")
        );

        when(productService.create(any(CreateProductRequest.class)))
                .thenThrow(new ProductAlreadyExistsException(request.sku()));

        mockMvc.perform(post("/api/products")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Produto já cadastrado"));
    }
    @Test
    void shouldUpdateProductSuccessfully() throws Exception {
        UUID id = UUID.randomUUID();

        UpdateProductRequest request = new UpdateProductRequest(
                "MOUSE-002",
                "Mouse Gamer Atualizado",
                "Mouse RGB atualizado",
                new BigDecimal("249.90")
        );

        ProductResponse response = new ProductResponse(
                id,
                request.sku(),
                request.name(),
                request.description(),
                request.price(),
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(productService.update(eq(id), any(UpdateProductRequest.class)))
                .thenReturn(response);

        mockMvc.perform(put("/api/products/{id}", id)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("MOUSE-002"))
                .andExpect(jsonPath("$.name").value("Mouse Gamer Atualizado"))
                .andExpect(jsonPath("$.price").value(249.90));
    }
    @Test
    void shouldReturn404WhenUpdatingNonExistentProduct() throws Exception {
        UUID id = UUID.randomUUID();

        UpdateProductRequest request = new UpdateProductRequest(
                "MOUSE-002",
                "Mouse Gamer",
                "Mouse RGB",
                new BigDecimal("249.90")
        );

        when(productService.update(eq(id), any(UpdateProductRequest.class)))
                .thenThrow(new ProductNotFoundException(id));

        mockMvc.perform(put("/api/products/{id}", id)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Produto não encontrado"));
    }
    @Test
    void shouldReturn409WhenUpdatingWithExistingSku() throws Exception {
        UUID id = UUID.randomUUID();

        UpdateProductRequest request = new UpdateProductRequest(
                "TECLADO-001",
                "Mouse Gamer",
                "Mouse RGB",
                new BigDecimal("249.90")
        );

        when(productService.update(eq(id), any(UpdateProductRequest.class)))
                .thenThrow(new ProductAlreadyExistsException(request.sku()));

        mockMvc.perform(put("/api/products/{id}", id)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Produto já cadastrado"));
    }
    @Test
    void shouldReturn400WhenUpdatingWithInvalidData() throws Exception {
        UUID id = UUID.randomUUID();

        UpdateProductRequest request = new UpdateProductRequest(
                "",
                "",
                "Descrição",
                new BigDecimal("-10.00")
        );

        mockMvc.perform(put("/api/products/{id}", id)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Erro de validação"));

        verify(productService, never())
                .update(eq(id), any(UpdateProductRequest.class));
    }
}
