package com.finovara.apigateway.security;

import lombok.RequiredArgsConstructor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.PathContainer;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class JwtGatewayFilter implements GlobalFilter, Ordered {

    private final JwtService jwtService;
    private final SecurityProperties securityProperties;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest sanitizedRequest = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove("X-User-Id");
                    headers.remove("X-Internal-Token");
                })
                .build();
        ServerWebExchange sanitizedExchange = exchange.mutate().request(sanitizedRequest).build();
        String path = sanitizedRequest.getPath().value();

        if (containsInternalSegment(sanitizedRequest.getPath())) {
            sanitizedExchange.getResponse().setStatusCode(HttpStatus.NOT_FOUND);
            return sanitizedExchange.getResponse().setComplete();
        }
        if (isWhitelisted(path)) {
            return chain.filter(sanitizedExchange);
        }

        String token = resolveToken(sanitizedRequest);
        if (token == null) {
            sanitizedExchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return sanitizedExchange.getResponse().setComplete();
        }

        return jwtService.isTokenValid(token)
                .flatMap(valid -> {
                    if (!valid) {
                        sanitizedExchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                        return sanitizedExchange.getResponse().setComplete();
                    }

                    Long userId = jwtService.extractUserId(token);
                    ServerHttpRequest authenticatedRequest = sanitizedRequest.mutate()
                            .headers(headers -> headers.set("X-User-Id", userId.toString()))
                            .build();

                    return chain.filter(sanitizedExchange.mutate().request(authenticatedRequest).build());
                });
    }

    @Override
    public int getOrder() {
        return -1;
    }

    private boolean isWhitelisted(String path) {
        return securityProperties.getWhitelist().stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private boolean containsInternalSegment(PathContainer path) {
        return path.elements().stream()
                .filter(PathContainer.PathSegment.class::isInstance)
                .map(PathContainer.PathSegment.class::cast)
                .anyMatch(segment -> "internal".equalsIgnoreCase(segment.valueToMatch()));
    }

    private String resolveToken(ServerHttpRequest request) {
        String authHeader = request.getHeaders().getFirst("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        HttpCookie cookie = request.getCookies().getFirst("oauth2_access_token");
        return cookie != null ? cookie.getValue() : null;
    }
}