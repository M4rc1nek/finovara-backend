package com.finovara.apigateway.fallback;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.ssl.enabled=false",
                "REDIS_HOST=localhost",
                "REDIS_PORT=6379",
                "REDIS_PASSWORD=",
                "JWT_SECRET_KEY=VGhpc0lzQVNlY3JldEtleUZvclRlc3RzVGhhdElzTG9uZ0Vub3VnaA=="
        }
)
class FallbackCircuitBreakerControllerIntegrationTest {

    private static final int AUTH_BACKEND_PORT = findUnusedPort();

    @LocalServerPort
    private int gatewayPort;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @DynamicPropertySource
    static void backendUrls(DynamicPropertyRegistry registry) {
        registry.add("ACTIVITY_LOG_BACKEND_URL", () -> "http://localhost:1");
        registry.add("NOTIFICATION_BACKEND_URL", () -> "http://localhost:1");
        registry.add("REPORT_BACKEND_URL", () -> "http://localhost:1");
        registry.add("AUTH_BACKEND_URL", () -> "http://localhost:" + AUTH_BACKEND_PORT);
        registry.add("SECURITY_MONITORING_BACKEND_URL", () -> "http://localhost:1");
        registry.add("FINANCE_BACKEND_URL", () -> "http://localhost:1");
    }

    @Test
    void shouldReturnFallbackAndOpenAuthCircuitBreakerAfterRepeatedBackendFailures() throws Exception {
        HttpResponse<String> response = null;
        HttpClient client = HttpClient.newHttpClient();
        for (int attempt = 0; attempt < 5; attempt++) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:" + gatewayPort + "/api/auth/test"))
                    .GET()
                    .build();
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        }

        assertThat(response).isNotNull();
        assertThat(response.statusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(response.body())
                .contains("Service is temporarily unavailable. Please try again later.")
                .contains("/fallback/auth");
        assertThat(circuitBreakerRegistry.circuitBreaker("auth").getState().name()).isEqualTo("OPEN");
    }

    private static int findUnusedPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not reserve an unused backend port for the test", exception);
        }
    }
}
