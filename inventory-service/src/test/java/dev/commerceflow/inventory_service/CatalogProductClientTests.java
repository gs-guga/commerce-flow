
package dev.commerceflow.inventory_service.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CatalogProductClientTests {

    private static final String CATALOG_URL = "http://catalog-service";

    private final UUID productId =
            UUID.fromString("7510b111-d8e4-46e9-b530-6c0c9ea844b6");

    private MockRestServiceServer mockServer;
    private CatalogProductClient catalogProductClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(CATALOG_URL);

        mockServer = MockRestServiceServer.bindTo(builder).build();

        catalogProductClient = new CatalogProductClient(builder.build());
    }

    @Test
    void shouldAcceptProductWhenCatalogReturns200() {
        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        """
                        {"id":"%s"}
                        """.formatted(productId),
                        MediaType.APPLICATION_JSON
                ));

        assertDoesNotThrow(
                () -> catalogProductClient.validateProductExists(productId)
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn404WhenProductDoesNotExist() {
        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.validateProductExists(productId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        mockServer.verify();
    }

    @Test
    void shouldReturn503WhenCatalogReturnsServerError() {
        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.validateProductExists(productId)
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        mockServer.verify();
    }

    @Test
    void shouldReturn503WhenCatalogReturns429() {
        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.validateProductExists(productId)
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        mockServer.verify();
    }

    @Test
    void shouldReturn502WhenCatalogReturnsUnexpectedClientError() {
        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.validateProductExists(productId)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
        mockServer.verify();
    }

    @Test
    void shouldReturn503WhenCatalogRequestTimesOut() {
        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(request -> {
                    throw new ResourceAccessException("Read timed out");
                });

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.validateProductExists(productId)
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        mockServer.verify();
    }

    @Test
    void shouldReturn502WhenCatalogReturnsDifferentProductId() {
        UUID differentProductId = UUID.randomUUID();

        mockServer.expect(requestTo(
                        CATALOG_URL + "/api/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        """
                        {"id":"%s"}
                        """.formatted(differentProductId),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> catalogProductClient.validateProductExists(productId)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
        mockServer.verify();
    }
}

