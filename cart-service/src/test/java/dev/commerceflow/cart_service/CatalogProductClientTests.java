package dev.commerceflow.cart_service;

import dev.commerceflow.cart_service.client.CatalogProductClient;
import dev.commerceflow.cart_service.client.CatalogProductResponse;
import dev.commerceflow.cart_service.exception.CatalogProductNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CatalogProductClientTests {

    private static final String CATALOG_URL = "http://catalog-service";

    private final UUID productId = UUID.randomUUID();

    private MockRestServiceServer mockServer;
    private CatalogProductClient catalogProductClient;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(CATALOG_URL);

        mockServer = MockRestServiceServer.bindTo(builder).build();

        catalogProductClient = new CatalogProductClient(
                builder.build()
        );
    }

    @Test
    void shouldReturnProductSnapshotWhenCatalogReturns200() {

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        """
                        {
                            "id": "%s",
                            "sku": "CF-TEST-001",
                            "name": "Produto de Teste",
                            "price": 29.90,
                            "active": true
                        }
                        """.formatted(productId),
                        MediaType.APPLICATION_JSON
                ));

        CatalogProductResponse product =
                catalogProductClient.getProduct(productId);

        assertEquals(productId, product.id());
        assertEquals("CF-TEST-001", product.sku());
        assertEquals("Produto de Teste", product.name());
        assertEquals(new BigDecimal("29.90"), product.price());
        assertTrue(product.active());

        mockServer.verify();
    }

    @Test
    void shouldReturn404WhenProductDoesNotExist() {

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThrows(
                CatalogProductNotFoundException.class,
                () -> catalogProductClient.getProduct(productId)
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn503WhenCatalogReturnsServerError() {

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.getProduct(productId)
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn503WhenCatalogReturns429() {

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.getProduct(productId)
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn502WhenCatalogReturnsUnexpectedClientError() {

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.getProduct(productId)
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn503WhenCatalogRequestTimesOut() {

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andRespond(request -> {
                    throw new ResourceAccessException("Read timed out");
                });

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.getProduct(productId)
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn502WhenCatalogResponseIsInvalid() {

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andRespond(withSuccess(
                        """
                        {
                            "id": "%s",
                            "sku": "",
                            "name": "",
                            "price": null,
                            "active": true
                        }
                        """.formatted(productId),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.getProduct(productId)
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn502WhenCatalogReturnsDifferentProductId() {

        UUID differentProductId = UUID.randomUUID();

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andRespond(withSuccess(
                        """
                        {
                            "id": "%s",
                            "sku": "CF-TEST-002",
                            "name": "Outro Produto",
                            "price": 39.90,
                            "active": true
                        }
                        """.formatted(differentProductId),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.getProduct(productId)
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectInactiveProduct() {

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andRespond(withSuccess(
                        """
                        {
                            "id": "%s",
                            "sku": "CF-TEST-003",
                            "name": "Produto Inativo",
                            "price": 49.90,
                            "active": false
                        }
                        """.formatted(productId),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.getProduct(productId)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        mockServer.verify();
    }
}