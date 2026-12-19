package dev.commerceflow.api_gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiGatewayCartRouteTests {

    private static final AtomicReference<CapturedRequest> CAPTURED_REQUEST =
            new AtomicReference<>();

    private static final AtomicReference<BackendResponse> BACKEND_RESPONSE =
            new AtomicReference<>(new BackendResponse(200, "{}"));

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private static final HttpServer CART_SERVER = startCartServer();

    @LocalServerPort
    private int gatewayPort;

    @DynamicPropertySource
    static void registerGatewayProperties(
            DynamicPropertyRegistry registry
    ) {
        registry.add(
                "CART_SERVICE_URL",
                () -> "http://127.0.0.1:"
                        + CART_SERVER.getAddress().getPort()
        );
    }

    @BeforeEach
    void resetBackend() {
        CAPTURED_REQUEST.set(null);
        BACKEND_RESPONSE.set(new BackendResponse(200, "{}"));
    }

    @AfterAll
    static void stopCartServer() {
        CART_SERVER.stop(0);
    }

    @Test
    void shouldForwardCartRootRequestAndBearerToken()
            throws Exception {

        String token = "Bearer test-cart-jwt";

        String requestBody = """
                {
                    "test": true
                }
                """;

        BACKEND_RESPONSE.set(
                new BackendResponse(
                        201,
                        "{\"status\":\"created\"}"
                )
        );

        HttpResponse<String> response = send(
                "POST",
                "/api/cart",
                requestBody,
                token
        );

        assertEquals(201, response.statusCode());
        assertEquals("{\"status\":\"created\"}", response.body());

        CapturedRequest request = capturedRequest();

        assertEquals("POST", request.method());
        assertEquals("/api/cart", request.path());
        assertEquals(token, request.authorization());
        assertEquals(requestBody, request.body());
    }

    @Test
    void shouldForwardCartSubpathAndQueryParameters()
            throws Exception {

        String token = "Bearer test-cart-jwt";

        String responseBody = """
                {
                    "status": "ACTIVE"
                }
                """;

        BACKEND_RESPONSE.set(
                new BackendResponse(200, responseBody)
        );

        HttpResponse<String> response = send(
                "GET",
                "/api/cart/active?includeItems=true",
                null,
                token
        );

        assertEquals(200, response.statusCode());
        assertEquals(responseBody, response.body());

        CapturedRequest request = capturedRequest();

        assertEquals("GET", request.method());
        assertEquals("/api/cart/active", request.path());
        assertEquals("includeItems=true", request.query());
        assertEquals(token, request.authorization());
    }

    @Test
    void shouldPropagateUnauthorizedResponseFromCart()
            throws Exception {

        BACKEND_RESPONSE.set(
                new BackendResponse(
                        401,
                        "{\"status\":401,\"detail\":\"Unauthorized\"}"
                )
        );

        HttpResponse<String> response = send(
                "GET",
                "/api/cart/active",
                null,
                null
        );

        assertEquals(401, response.statusCode());

        CapturedRequest request = capturedRequest();

        assertEquals("GET", request.method());
        assertEquals("/api/cart/active", request.path());
        assertEquals(null, request.authorization());
    }

    @Test
    void shouldPropagateForbiddenResponseFromCart()
            throws Exception {

        BACKEND_RESPONSE.set(
                new BackendResponse(
                        403,
                        "{\"status\":403,\"detail\":\"Forbidden\"}"
                )
        );

        HttpResponse<String> response = send(
                "POST",
                "/api/cart",
                null,
                "Bearer customer-token"
        );

        assertEquals(403, response.statusCode());

        CapturedRequest request = capturedRequest();

        assertEquals("POST", request.method());
        assertEquals("/api/cart", request.path());
        assertEquals(
                "Bearer customer-token",
                request.authorization()
        );
    }

    private HttpResponse<String> send(
            String method,
            String path,
            String body,
            String authorization
    ) throws IOException, InterruptedException {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:" + gatewayPort + path
                ))
                .header("Accept", "application/json");

        if (authorization != null) {
            builder.header("Authorization", authorization);
        }

        HttpRequest.BodyPublisher bodyPublisher =
                body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body);

        if (body != null) {
            builder.header("Content-Type", "application/json");
        }

        HttpRequest request = builder
                .method(method, bodyPublisher)
                .build();

        return HTTP_CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private CapturedRequest capturedRequest() {

        CapturedRequest request = CAPTURED_REQUEST.get();

        assertNotNull(
                request,
                "The Gateway did not forward the request to Cart Service."
        );

        return request;
    }

    private static HttpServer startCartServer() {

        try {
            HttpServer server = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", 0),
                    0
            );

            server.createContext(
                    "/",
                    ApiGatewayCartRouteTests::handleRequest
            );

            server.start();

            return server;

        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void handleRequest(HttpExchange exchange)
            throws IOException {

        String body = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
        );

        CAPTURED_REQUEST.set(
                new CapturedRequest(
                        exchange.getRequestMethod(),
                        exchange.getRequestURI().getRawPath(),
                        exchange.getRequestURI().getRawQuery(),
                        exchange.getRequestHeaders()
                                .getFirst("Authorization"),
                        body
                )
        );

        BackendResponse backend = BACKEND_RESPONSE.get();

        byte[] responseBody = backend.body()
                .getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json"
        );

        exchange.sendResponseHeaders(
                backend.status(),
                responseBody.length
        );

        try (var output = exchange.getResponseBody()) {
            output.write(responseBody);
        }
    }

    private record CapturedRequest(
            String method,
            String path,
            String query,
            String authorization,
            String body
    ) {
    }

    private record BackendResponse(
            int status,
            String body
    ) {
    }
}