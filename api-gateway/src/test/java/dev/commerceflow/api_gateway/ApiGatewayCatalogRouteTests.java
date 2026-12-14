
package dev.commerceflow.api_gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiGatewayCatalogRouteTests {

    private static final String PRODUCT_ID =
            "9ed00000-0000-0000-0000-000000000001";

    private static final AtomicReference<RecordedRequest> LAST_REQUEST =
            new AtomicReference<>();

    private static final AtomicReference<BackendResponse> NEXT_RESPONSE =
            new AtomicReference<>(
                    new BackendResponse(200, "{}", Map.of())
            );

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private static final HttpServer CATALOG_SERVER = startCatalogServer();

    @LocalServerPort
    private int gatewayPort;

    @DynamicPropertySource
    static void registerGatewayProperties(DynamicPropertyRegistry registry) {

        registry.add(
                "CATALOG_SERVICE_URL",
                () -> "http://127.0.0.1:"
                        + CATALOG_SERVER.getAddress().getPort()
        );
    }

    @BeforeEach
    void resetMockBackend() {
        LAST_REQUEST.set(null);
        NEXT_RESPONSE.set(new BackendResponse(200, "{}", Map.of()));
    }

    @AfterAll
    static void stopCatalogServer() {
        CATALOG_SERVER.stop(0);
    }

    @Test
    void shouldForwardProductListAndPaginationParameters() throws Exception {
        String responseBody = """
                {
                    "content": [],
                    "totalElements": 0
                }
                """;

        NEXT_RESPONSE.set(
                new BackendResponse(200, responseBody, Map.of())
        );

        HttpResponse<String> response = send(
                "GET",
                "/api/products?page=1&size=10",
                null
        );

        assertEquals(200, response.statusCode());
        assertEquals(responseBody, response.body());

        RecordedRequest request = capturedRequest();

        assertEquals("GET", request.method());
        assertEquals("/api/products", request.path());
        assertEquals("page=1&size=10", request.query());
    }

    @Test
    void shouldForwardProductSearchById() throws Exception {
        String responseBody = """
                {
                    "id": "%s"
                }
                """.formatted(PRODUCT_ID);

        NEXT_RESPONSE.set(
                new BackendResponse(200, responseBody, Map.of())
        );

        HttpResponse<String> response = send(
                "GET",
                "/api/products/" + PRODUCT_ID,
                null
        );

        assertEquals(200, response.statusCode());
        assertEquals(responseBody, response.body());

        RecordedRequest request = capturedRequest();

        assertEquals("GET", request.method());
        assertEquals("/api/products/" + PRODUCT_ID, request.path());
    }

    @Test
    void shouldForwardProductCreationRequest() throws Exception {
        String requestBody = """
                {
                    "name": "Mouse Gamer",
                    "sku": "GATEWAY-MOUSE-001",
                    "price": 199.90
                }
                """;

        String responseBody = """
                {
                    "id": "%s",
                    "name": "Mouse Gamer"
                }
                """.formatted(PRODUCT_ID);

        NEXT_RESPONSE.set(
                new BackendResponse(201, responseBody, Map.of())
        );

        HttpResponse<String> response = send(
                "POST",
                "/api/products",
                requestBody
        );

        assertEquals(201, response.statusCode());
        assertEquals(responseBody, response.body());

        RecordedRequest request = capturedRequest();

        assertEquals("POST", request.method());
        assertEquals("/api/products", request.path());
        assertEquals(requestBody, request.body());
        assertTrue(request.contentType().startsWith("application/json"));
        assertEquals("application/json", request.accept());
    }

    @Test
    void shouldForwardProductUpdateRequest() throws Exception {
        String requestBody = """
                {
                    "name": "Mouse Gamer Updated",
                    "sku": "GATEWAY-MOUSE-001",
                    "price": 249.90
                }
                """;

        String responseBody = """
                {
                    "id": "%s",
                    "name": "Mouse Gamer Updated"
                }
                """.formatted(PRODUCT_ID);

        NEXT_RESPONSE.set(
                new BackendResponse(200, responseBody, Map.of())
        );

        HttpResponse<String> response = send(
                "PUT",
                "/api/products/" + PRODUCT_ID,
                requestBody
        );

        assertEquals(200, response.statusCode());
        assertEquals(responseBody, response.body());

        RecordedRequest request = capturedRequest();

        assertEquals("PUT", request.method());
        assertEquals("/api/products/" + PRODUCT_ID, request.path());
        assertEquals(requestBody, request.body());
        assertTrue(request.contentType().startsWith("application/json"));
    }

    @Test
    void shouldForwardProductDeletionRequest() throws Exception {
        NEXT_RESPONSE.set(
                new BackendResponse(204, "", Map.of())
        );

        HttpResponse<String> response = send(
                "DELETE",
                "/api/products/" + PRODUCT_ID,
                null
        );

        assertEquals(204, response.statusCode());

        RecordedRequest request = capturedRequest();

        assertEquals("DELETE", request.method());
        assertEquals("/api/products/" + PRODUCT_ID, request.path());
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 404, 409, 500})
    void shouldPropagateCatalogErrorResponses(int backendStatus)
            throws Exception {

        String errorBody = """
                {
                    "status": %d,
                    "detail": "Error returned by Catalog"
                }
                """.formatted(backendStatus);

        NEXT_RESPONSE.set(
                new BackendResponse(
                        backendStatus,
                        errorBody,
                        Map.of("Content-Type", "application/problem+json")
                )
        );

        HttpResponse<String> response = send(
                "GET",
                "/api/products/" + PRODUCT_ID,
                null
        );

        assertEquals(backendStatus, response.statusCode());
        assertEquals(errorBody, response.body());

        RecordedRequest request = capturedRequest();

        assertEquals("GET", request.method());
        assertEquals("/api/products/" + PRODUCT_ID, request.path());
    }

    private HttpResponse<String> send(
            String method,
            String path,
            String body
    ) throws IOException, InterruptedException {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:" + gatewayPort + path
                ))
                .header("Accept", "application/json");

        HttpRequest.BodyPublisher bodyPublisher;

        if (body != null) {
            builder.header("Content-Type", "application/json");
            bodyPublisher = HttpRequest.BodyPublishers.ofString(body);
        } else {
            bodyPublisher = HttpRequest.BodyPublishers.noBody();
        }

        HttpRequest request = builder
                .method(method, bodyPublisher)
                .build();

        return HTTP_CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private RecordedRequest capturedRequest() {
        RecordedRequest request = LAST_REQUEST.get();

        assertNotNull(
                request,
                "O Gateway não encaminhou a requisição ao Catalog."
        );

        return request;
    }

    private static HttpServer startCatalogServer() {
        try {
            HttpServer server = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", 0),
                    0
            );

            server.createContext("/", ApiGatewayCatalogRouteTests::handleRequest);
            server.start();

            return server;

        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void handleRequest(HttpExchange exchange)
            throws IOException {

        String requestBody = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
        );

        LAST_REQUEST.set(
                new RecordedRequest(
                        exchange.getRequestMethod(),
                        exchange.getRequestURI().getRawPath(),
                        exchange.getRequestURI().getRawQuery(),
                        exchange.getRequestHeaders().getFirst("Content-Type"),
                        exchange.getRequestHeaders().getFirst("Accept"),
                        requestBody
                )
        );

        BackendResponse backendResponse = NEXT_RESPONSE.get();

        backendResponse.headers().forEach(
                (name, value) ->
                        exchange.getResponseHeaders().set(name, value)
        );

        byte[] responseBody = backendResponse.body()
                .getBytes(StandardCharsets.UTF_8);

        boolean hasNoBody = backendResponse.status() == 204
                || backendResponse.status() == 304;

        exchange.sendResponseHeaders(
                backendResponse.status(),
                hasNoBody ? -1 : responseBody.length
        );

        try (var output = exchange.getResponseBody()) {
            if (!hasNoBody) {
                output.write(responseBody);
            }
        }
    }

    private record RecordedRequest(
            String method,
            String path,
            String query,
            String contentType,
            String accept,
            String body
    ) {
    }

    private record BackendResponse(
            int status,
            String body,
            Map<String, String> headers
    ) {
    }
}
