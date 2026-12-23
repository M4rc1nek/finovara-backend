package com.finovara.apigateway.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import org.mockito.ArgumentCaptor;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtGatewayFilterTest {

    private JwtService jwtService;
    private SecurityProperties securityProperties;
    private GatewayFilterChain chain;
    private JwtGatewayFilter filter;

    @BeforeEach
    void setUp() {
        jwtService = mock(JwtService.class);
        securityProperties = mock(SecurityProperties.class);
        chain = mock(GatewayFilterChain.class);
        when(securityProperties.getWhitelist()).thenReturn(List.of("/public/**"));
        when(chain.filter(any())).thenReturn(Mono.empty());
        filter = new JwtGatewayFilter(jwtService, securityProperties);
    }

    @Test
    void returnsNotFoundForInternalPath() {
        assertInternalPathNotFound(MockServerHttpRequest.get("/api/internal/resource").build());
    }

    @Test
    void returnsNotFoundForPercentEncodedInternalPathSegment() {
        assertInternalPathNotFound(MockServerHttpRequest.method(
                HttpMethod.GET, URI.create("https://localhost/%69nternal/resource")).build());
    }

    @Test
    void stripsClientSuppliedIdentityAndInternalTokenOnWhitelistedPath() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/public/data")
                        .header("X-User-Id", "999")
                        .header("X-Internal-Token", "forged")
                        .build());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        ArgumentCaptor<ServerWebExchange> forwardedExchange =
                ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(forwardedExchange.capture());
        var request = forwardedExchange.getValue().getRequest();
        assertNull(request.getHeaders().getFirst("X-User-Id"));
        assertNull(request.getHeaders().getFirst("X-Internal-Token"));
    }

    @Test
    void replacesClientSuppliedIdentityWithJwtIdentity() {
        when(jwtService.isTokenValid("valid-token")).thenReturn(Mono.just(true));
        when(jwtService.extractUserId("valid-token")).thenReturn(42L);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/protected/data")
                        .header("Authorization", "Bearer valid-token")
                        .header("X-User-Id", "999")
                        .header("X-Internal-Token", "forged")
                        .build());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        ArgumentCaptor<ServerWebExchange> forwardedExchange =
                ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(forwardedExchange.capture());
        var headers = forwardedExchange.getValue().getRequest().getHeaders();
        assertEquals("42", headers.getFirst("X-User-Id"));
        assertNull(headers.getFirst("X-Internal-Token"));
    }

    private void assertInternalPathNotFound(MockServerHttpRequest request) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        assertEquals(HttpStatus.NOT_FOUND, exchange.getResponse().getStatusCode());
        verify(chain, never()).filter(any());
    }
}
