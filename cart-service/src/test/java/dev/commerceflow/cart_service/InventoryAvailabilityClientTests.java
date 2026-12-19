package dev.commerceflow.cart_service;

import dev.commerceflow.cart_service.client.InventoryAvailabilityClient;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class InventoryAvailabilityClientTests {

    private static final String INVENTORY_URL = "http://inventory-service";
    private static final String ACCESS_TOKEN = "test-access-token";

    private final UUID productId = UUID.randomUUID();

    private MockRestServiceServer mockServer;
    private InventoryAvailabilityClient inventoryAvailabilityClient;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(INVENTORY_URL);

        mockServer = MockRestServiceServer.bindTo(builder).build();

        inventoryAvailabilityClient =
                new InventoryAvailabilityClient(builder.build());
    }

    @Test
    void shouldReturnAvailableQuantityAndForwardBearerToken() {

        mockServer.expect(requestTo(
                        INVENTORY_URL + "/api/inventory/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + ACCESS_TOKEN
                ))
                .andRespond(withSuccess(
                        """
                        {
                            "id": "%s",
                            "productId": "%s",
                            "quantityOnHand": 10,
                            "quantityReserved": 3,
                            "quantityAvailable": 7
                        }
                        """.formatted(UUID.randomUUID(), productId),
                        MediaType.APPLICATION_JSON
                ));

        long available = inventoryAvailabilityClient.getAvailableQuantity(
                productId,
                ACCESS_TOKEN
        );

        assertEquals(7L, available);

        mockServer.verify();
    }

    @Test
    void shouldReturnZeroWhenInventoryDoesNotExist() {

        mockServer.expect(requestTo(
                        INVENTORY_URL + "/api/inventory/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + ACCESS_TOKEN
                ))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        long available = inventoryAvailabilityClient.getAvailableQuantity(
                productId,
                ACCESS_TOKEN
        );

        assertEquals(0L, available);

        mockServer.verify();
    }

    @Test
    void shouldReturn503WhenInventoryReturnsServerError() {

        mockServer.expect(requestTo(
                        INVENTORY_URL + "/api/inventory/" + productId))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryAvailabilityClient.getAvailableQuantity(
                        productId,
                        ACCESS_TOKEN
                )
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn503WhenInventoryReturns429() {

        mockServer.expect(requestTo(
                        INVENTORY_URL + "/api/inventory/" + productId))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryAvailabilityClient.getAvailableQuantity(
                        productId,
                        ACCESS_TOKEN
                )
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn503WhenInventoryRequestTimesOut() {

        mockServer.expect(requestTo(
                        INVENTORY_URL + "/api/inventory/" + productId))
                .andRespond(request -> {
                    throw new ResourceAccessException("Read timed out");
                });

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryAvailabilityClient.getAvailableQuantity(
                        productId,
                        ACCESS_TOKEN
                )
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn502WhenInventoryRejectsForwardedToken() {

        mockServer.expect(requestTo(
                        INVENTORY_URL + "/api/inventory/" + productId))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryAvailabilityClient.getAvailableQuantity(
                        productId,
                        ACCESS_TOKEN
                )
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn502WhenInventoryReturnsDifferentProductId() {

        UUID differentProductId = UUID.randomUUID();

        mockServer.expect(requestTo(
                        INVENTORY_URL + "/api/inventory/" + productId))
                .andRespond(withSuccess(
                        """
                        {
                            "productId": "%s",
                            "quantityAvailable": 10
                        }
                        """.formatted(differentProductId),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryAvailabilityClient.getAvailableQuantity(
                        productId,
                        ACCESS_TOKEN
                )
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldReturn502WhenInventoryReturnsInvalidQuantity() {

        mockServer.expect(requestTo(
                        INVENTORY_URL + "/api/inventory/" + productId))
                .andRespond(withSuccess(
                        """
                        {
                            "productId": "%s",
                            "quantityAvailable": -1
                        }
                        """.formatted(productId),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryAvailabilityClient.getAvailableQuantity(
                        productId,
                        ACCESS_TOKEN
                )
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );

        mockServer.verify();
    }
}