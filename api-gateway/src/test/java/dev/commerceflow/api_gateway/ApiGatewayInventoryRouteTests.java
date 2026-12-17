package dev.commerceflow.api_gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiGatewayInventoryRouteTests {

    private static final AtomicReference<String> AUTHORIZATION =
            new AtomicReference<>();

    private static final AtomicReference<String> REQUEST_PATH =
            new AtomicReference<>();

    private static final AtomicReference<BackendResponse> BACKEND_RESPONSE =
            new AtomicReference<>(new BackendResponse(200, "{}"));

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private static final HttpServer INVENTORY_SERVER = startServer();

    @LocalServerPort
    private int gatewayPort;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add(
                "INVENTORY_SERVICE_URL",
                () -> "http://127.0.0.1:" +
                        INVENTORY_SERVER.getAddress().getPort()
        );
    }

    @BeforeEach
    void resetBackend() {
        AUTHORIZATION.set(null);
        REQUEST_PATH.set(null);
        BACKEND_RESPONSE.set(new BackendResponse(200, "{}"));
    }

    @AfterAll
    static void stopServer() {
        INVENTORY_SERVER.stop(0);
    }

    @Test
    void shouldForwardAuthenticatedRequestAndBearerToken()
            throws Exception {

        String path = "/api/inventory/7510b111-d8e4-46e9-b530-6c0c9ea844b6";
        String token = "Bearer test-jwt-token";

        HttpResponse<String> response = send(path, token);

        assertEquals(200, response.statusCode());
        assertEquals(path, REQUEST_PATH.get());
        assertEquals(token, AUTHORIZATION.get());
    }

    @Test
    void shouldPropagateUnauthorizedResponseFromInventory()
            throws Exception {

        BACKEND_RESPONSE.set(
                new BackendResponse(401, "{\"status\":401}")
        );

        String path = "/api/inventory/7510b111-d8e4-46e9-b530-6c0c9ea844b6";

        HttpResponse<String> response = send(path, null);

        assertEquals(401, response.statusCode());
        assertEquals(path, REQUEST_PATH.get());
        assertEquals(null, AUTHORIZATION.get());
    }

    private HttpResponse<String> send(
            String path,
            String authorization
    ) throws IOException, InterruptedException {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:" + gatewayPort + path
                ))
                .GET();

        if (authorization != null) {
            builder.header("Authorization", authorization);
        }

        return HTTP_CLIENT.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private static HttpServer startServer() {
        try {
            HttpServer server = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", 0),
                    0
            );

            server.createContext("/", ApiGatewayInventoryRouteTests::handle);
            server.start();

            return server;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void handle(HttpExchange exchange) throws IOException {
        exchange.getRequestBody().readAllBytes();

        REQUEST_PATH.set(exchange.getRequestURI().getRawPath());
        AUTHORIZATION.set(
                exchange.getRequestHeaders().getFirst("Authorization")
        );

        BackendResponse backend = BACKEND_RESPONSE.get();

        byte[] body = backend.body().getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json"
        );

        exchange.sendResponseHeaders(backend.status(), body.length);

        try (var output = exchange.getResponseBody()) {
            output.write(body);
        }
    }

    private record BackendResponse(int status, String body) {
    }
}