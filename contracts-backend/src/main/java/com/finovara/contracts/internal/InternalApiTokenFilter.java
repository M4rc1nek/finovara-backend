package com.finovara.contracts.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class InternalApiTokenFilter extends OncePerRequestFilter {

    static final String TOKEN_HEADER = "X-Internal-Token";

    private final byte[] expectedToken;

    public InternalApiTokenFilter(String expectedToken) {
        this.expectedToken = expectedToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String servletPath = request.getServletPath();
        if (!isInternalPath(servletPath)) {
            filterChain.doFilter(request, response);
            return;
        }

        String providedToken = request.getHeader(TOKEN_HEADER);
        if (providedToken == null || !MessageDigest.isEqual(
                expectedToken, providedToken.getBytes(StandardCharsets.UTF_8))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isInternalPath(String servletPath) {
        return "/internal".equals(servletPath) || servletPath.startsWith("/internal/");
    }
}
