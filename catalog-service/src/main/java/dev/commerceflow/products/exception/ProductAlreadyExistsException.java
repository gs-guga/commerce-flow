package dev.commerceflow.products.exception;

public class ProductAlreadyExistsException extends RuntimeException {

    public ProductAlreadyExistsException(String sku) {
        super("Já existe um produto cadastrado com o SKU: " + sku);
    }
}
