
package dev.commerceflow.products.controller;

import dev.commerceflow.products.dto.CreateProductRequest;
import dev.commerceflow.products.dto.ProductResponse;
import dev.commerceflow.products.dto.UpdateProductRequest;
import dev.commerceflow.products.service.ProductService;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import java.util.UUID;

@Tag(
        name = "Products",
        description = "Endpoints para gerenciamento do catálogo de produtos"
)
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }


    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Cadastrar produto",
            description = "Cadastra um novo produto no catálogo."
    )
    @ApiResponse(responseCode = "201", description = "Produto cadastrado com sucesso")
    @ApiResponse(responseCode = "409", description = "Já existe um produto com esse SKU")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    public ProductResponse create(
            @Valid @RequestBody CreateProductRequest request
    ) {
        return productService.create(request);
    }



    @GetMapping
    @Operation(
            summary = "Listar produtos",
            description = "Retorna os produtos cadastrados com suporte a paginação e ordenação."
    )
    @ApiResponse(responseCode = "200", description = "Página de produtos retornada com sucesso")
    @ApiResponse(responseCode = "400", description = "Parâmetros de paginação inválidos")
    public Page<ProductResponse> findAll(
            @ParameterObject Pageable pageable
    ) {
        return productService.findAll(pageable);
    }




    @GetMapping("/{id}")
    @Operation(
            summary = "Buscar produto por ID",
            description = "Busca um produto específico utilizando seu identificador UUID."
    )
    @ApiResponse(responseCode = "200", description = "Produto encontrado com sucesso")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    public ProductResponse findById(@PathVariable UUID id) {
        return productService.findById(id);
    }




    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Excluir produto",
            description = "Remove um produto do catálogo utilizando seu identificador UUID."
    )
    @ApiResponse(responseCode = "204", description = "Produto excluído com sucesso")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    public void delete(@PathVariable UUID id) {
        productService.delete(id);
    }




    @PutMapping("/{id}")
    @Operation(
            summary = "Atualizar produto",
            description = "Atualiza os dados de um produto existente."
    )
    @ApiResponse(responseCode = "200", description = "Produto atualizado com sucesso")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @ApiResponse(responseCode = "409", description = "SKU já cadastrado")
    public ProductResponse update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateProductRequest request
    ) {
        return productService.update(id, request);
    }
}

