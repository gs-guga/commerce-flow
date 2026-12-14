
package dev.commerceflow.api_gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiGatewayIdentityRouteTests {

    @LocalServerPort
    private int gatewayPort;

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private static final AtomicReference<CapturedRequest> CAPTURED_REQUEST =
            new AtomicReference<>();

    private static final AtomicReference<BackendResponse> BACKEND_RESPONSE =
            new AtomicReference<>(
                    new BackendResponse(200, "{\"message\":\"success\"}")
            );

    private static final HttpServer IDENTITY_SERVER = startIdentityServer();

    private static HttpServer startIdentityServer() {
        try {
            HttpServer server = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", 0),
                    0
            );

            server.createContext("/", ApiGatewayIdentityRouteTests::handleRequest);
            server.start();

            return server;

        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void handleRequest(HttpExchange exchange) throws IOException {

        String body = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
        );

        CAPTURED_REQUEST.set(
                new CapturedRequest(
                        exchange.getRequestMethod(),
                        exchange.getRequestURI().getRawPath(),
                        exchange.getRequestURI().getRawQuery(),
                        exchange.getRequestHeaders().getFirst("Authorization"),
                        exchange.getRequestHeaders().getFirst("Content-Type"),
                        body
                )
        );

        BackendResponse response = BACKEND_RESPONSE.get();

        byte[] responseBody = response.body().getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json"
        );

        exchange.sendResponseHeaders(
                response.status(),
                responseBody.length
        );

        exchange.getResponseBody().write(responseBody);
        exchange.close();
    }

    @DynamicPropertySource
    static void registerGatewayProperties(DynamicPropertyRegistry registry) {

        registry.add(
                "IDENTITY_SERVICE_URL",
                () -> "http://127.0.0.1:"
                        + IDENTITY_SERVER.getAddress().getPort()
        );
    }
    @AfterAll
    static void stopIdentityServer() {
        IDENTITY_SERVER.stop(0);
    }

    @BeforeEach
    void resetBackend() {
        CAPTURED_REQUEST.set(null);
        BACKEND_RESPONSE.set(
                new BackendResponse(200, "{\"message\":\"success\"}")
        );
    }

    @Test
    void shouldForwardLoginRequest() throws Exception {

        BACKEND_RESPONSE.set(
                new BackendResponse(
                        200,
                        "{\"token\":\"mock-jwt-token\"}"
                )
        );

        String body = """
                {
                    "email": "admin@commerceflow.com",
                    "password": "Admin123!"
                }
                """;

        HttpResponse<String> response = sendRequest(
                "POST",
                "/api/auth/login",
                body,
                null
        );

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("mock-jwt-token"));

        assertEquals("POST", CAPTURED_REQUEST.get().method());
        assertEquals("/api/auth/login", CAPTURED_REQUEST.get().path());
        assertTrue(CAPTURED_REQUEST.get().body().contains("admin@commerceflow.com"));
    }

    @Test
    void shouldForwardLoginUnauthorizedResponse() throws Exception {

        BACKEND_RESPONSE.set(
                new BackendResponse(
                        401,
                        "{\"detail\":\"Invalid credentials\"}"
                )
        );

        String body = """
                {
                    "email": "invalid@commerceflow.com",
                    "password": "WrongPassword"
                }
                """;

        HttpResponse<String> response = sendRequest(
                "POST",
                "/api/auth/login",
                body,
                null
        );

        assertEquals(401, response.statusCode());
        assertEquals("POST", CAPTURED_REQUEST.get().method());
        assertEquals("/api/auth/login", CAPTURED_REQUEST.get().path());
    }

    @Test
    void shouldForwardUsersRequestWithBearerToken() throws Exception {

        String token = "Bearer mock-jwt-token";

        BACKEND_RESPONSE.set(
                new BackendResponse(
                        200,
                        "[{\"email\":\"admin@commerceflow.com\",\"role\":\"ADMIN\"}]"
                )
        );

        HttpResponse<String> response = sendRequest(
                "GET",
                "/api/users?page=0&size=10",
                null,
                token
        );

        assertEquals(200, response.statusCode());

        assertEquals("GET", CAPTURED_REQUEST.get().method());
        assertEquals("/api/users", CAPTURED_REQUEST.get().path());
        assertEquals("page=0&size=10", CAPTURED_REQUEST.get().query());
        assertEquals(token, CAPTURED_REQUEST.get().authorization());
    }

    @Test
    void shouldForwardGetUserByIdRequest() throws Exception {

        UUID userId = UUID.randomUUID();

        HttpResponse<String> response = sendRequest(
                "GET",
                "/api/users/" + userId,
                null,
                "Bearer mock-jwt-token"
        );

        assertEquals(200, response.statusCode());

        assertEquals("GET", CAPTURED_REQUEST.get().method());
        assertEquals("/api/users/" + userId, CAPTURED_REQUEST.get().path());
        assertEquals(
                "Bearer mock-jwt-token",
                CAPTURED_REQUEST.get().authorization()
        );
    }

    @Test
    void shouldForwardUserCreationRequest() throws Exception {

        String body = """
                {
                    "name": "Gateway Test User",
                    "email": "gateway.test@commerceflow.com",
                    "password": "GatewayTest123!"
                }
                """;

        BACKEND_RESPONSE.set(
                new BackendResponse(
                        201,
                        "{\"email\":\"gateway.test@commerceflow.com\",\"role\":\"CUSTOMER\"}"
                )
        );

        HttpResponse<String> response = sendRequest(
                "POST",
                "/api/users",
                body,
                "Bearer mock-jwt-token"
        );

        assertEquals(201, response.statusCode());

        assertEquals("POST", CAPTURED_REQUEST.get().method());
        assertEquals("/api/users", CAPTURED_REQUEST.get().path());
        assertTrue(
                CAPTURED_REQUEST.get().body()
                        .contains("gateway.test@commerceflow.com")
        );
    }

    @Test
    void shouldForwardUserUpdateRequest() throws Exception {

        UUID userId = UUID.randomUUID();

        String body = """
                {
                    "name": "Updated Gateway User",
                    "email": "updated.gateway@commerceflow.com"
                }
                """;

        HttpResponse<String> response = sendRequest(
                "PUT",
                "/api/users/" + userId,
                body,
                "Bearer mock-jwt-token"
        );

        assertEquals(200, response.statusCode());

        assertEquals("PUT", CAPTURED_REQUEST.get().method());
        assertEquals("/api/users/" + userId, CAPTURED_REQUEST.get().path());
        assertTrue(
                CAPTURED_REQUEST.get().body()
                        .contains("Updated Gateway User")
        );
    }

    @Test
    void shouldForwardUserDeletionRequest() throws Exception {

        UUID userId = UUID.randomUUID();

        BACKEND_RESPONSE.set(
                new BackendResponse(204, "")
        );

        HttpResponse<String> response = sendRequest(
                "DELETE",
                "/api/users/" + userId,
                null,
                "Bearer mock-jwt-token"
        );

        assertEquals(204, response.statusCode());

        assertEquals("DELETE", CAPTURED_REQUEST.get().method());
        assertEquals("/api/users/" + userId, CAPTURED_REQUEST.get().path());
    }

    @Test
    void shouldForwardUnauthorizedResponse() throws Exception {

        BACKEND_RESPONSE.set(
                new BackendResponse(
                        401,
                        "{\"detail\":\"Unauthorized\"}"
                )
        );

        HttpResponse<String> response = sendRequest(
                "GET",
                "/api/users",
                null,
                null
        );

        assertEquals(401, response.statusCode());
        assertEquals("GET", CAPTURED_REQUEST.get().method());
    }

    @Test
    void shouldForwardForbiddenResponse() throws Exception {

        BACKEND_RESPONSE.set(
                new BackendResponse(
                        403,
                        "{\"detail\":\"Forbidden\"}"
                )
        );

        HttpResponse<String> response = sendRequest(
                "GET",
                "/api/users",
                null,
                "Bearer customer-mock-token"
        );

        assertEquals(403, response.statusCode());
        assertEquals(
                "Bearer customer-mock-token",
                CAPTURED_REQUEST.get().authorization()
        );
    }

    private HttpResponse<String> sendRequest(
            String method,
            String path,
            String body,
            String authorization
    ) throws Exception {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:" + gatewayPort + path
                ))
                .header("Accept", "application/json");

        if (authorization != null) {
            builder.header("Authorization", authorization);
        }

        if (body != null) {
            builder.header("Content-Type", "application/json");
        }

        HttpRequest.BodyPublisher bodyPublisher =
                body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body);

        builder.method(method, bodyPublisher);

        return HTTP_CLIENT.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private record CapturedRequest(
            String method,
            String path,
            String query,
            String authorization,
            String contentType,
            String body
    ) {}

    private record BackendResponse(
            int status,
            String body
    ) {}
}

