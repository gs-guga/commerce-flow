package dev.commerceflow.cart_service.client;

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
public class InventoryAvailabilityClient {

    private final RestClient restClient;

    public InventoryAvailabilityClient(
            @Qualifier("inventoryRestClient") RestClient restClient
    ) {
        this.restClient = restClient;
    }

    public long getAvailableQuantity(
            UUID productId,
            String accessToken
    ) {
        try {

            InventoryAvailabilityResponse inventory = restClient.get()
                    .uri("/api/inventory/{productId}", productId)
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(InventoryAvailabilityResponse.class);

            if (inventory == null
                    || !productId.equals(inventory.productId())
                    || inventory.quantityAvailable() == null
                    || inventory.quantityAvailable() < 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Inventory Service returned an invalid response"
                );
            }

            return inventory.quantityAvailable();

        } catch (RestClientResponseException exception) {

            // Produto sem registro de estoque: disponibilidade zero.
            if (exception.getStatusCode().value() == 404) {
                return 0L;
            }

            // A consulta não pode prosseguir se o serviço estiver indisponível.
            if (exception.getStatusCode().is5xxServerError()
                    || exception.getStatusCode().value() == 429) {

                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Inventory Service is unavailable",
                        exception
                );
            }

            // O token encaminhado foi rejeitado pelo serviço dependente.
            if (exception.getStatusCode().value() == 401
                    || exception.getStatusCode().value() == 403) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Inventory Service rejected the forwarded authentication",
                        exception
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Inventory Service returned an unexpected response",
                    exception
            );

        } catch (ResourceAccessException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to communicate with Inventory Service",
                    exception
            );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Invalid response from Inventory Service",
                    exception
            );
        }
    }
}