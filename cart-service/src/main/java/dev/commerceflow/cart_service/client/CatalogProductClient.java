package dev.commerceflow.cart_service.client;

import dev.commerceflow.cart_service.exception.CatalogProductNotFoundException;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Component
public class CatalogProductClient {

    private final RestClient restClient;

    public CatalogProductClient(
            @Qualifier("catalogRestClient") RestClient restClient
    ) {
        this.restClient = restClient;
    }

    public CatalogProductResponse getProduct(UUID productId) {

        try {

            CatalogProductResponse product = restClient.get()
                    .uri("/api/products/{productId}", productId)
                    .retrieve()
                    .body(CatalogProductResponse.class);

            if (product == null
                    || !productId.equals(product.id())
                    || product.sku() == null
                    || product.sku().isBlank()
                    || product.name() == null
                    || product.name().isBlank()
                    || product.price() == null
                    || product.price().signum() < 0
                    || product.active() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Catalog Service returned an invalid product response"
                );
            }

            if (!product.active()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Product is inactive in Catalog Service"
                );
            }

            return product;

        } catch (RestClientResponseException exception) {

            if (exception.getStatusCode().value() == 404) {
                throw new CatalogProductNotFoundException(productId);
            }

            if (exception.getStatusCode().is5xxServerError()
                    || exception.getStatusCode().value() == 429) {

                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Catalog Service is unavailable",
                        exception
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Catalog Service returned an unexpected response",
                    exception
            );

        } catch (ResourceAccessException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to communicate with Catalog Service",
                    exception
            );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Invalid response from Catalog Service",
                    exception
            );
        }
    }
}