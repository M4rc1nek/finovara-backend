package com.finovara.contracts.internal;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InternalApiTokenFilterTest {

    private static final String API_TOKEN = "test-internal-api-token";

    private InternalApiTokenFilter filter;

    @BeforeEach
    void setUp() {
        filter = new InternalApiTokenFilter(API_TOKEN);
    }

    @Test
    void rejectsInternalRequestWithoutToken() throws Exception {
        assertRejected(null);
    }

    @Test
    void rejectsInternalRequestWithWrongToken() throws Exception {
        assertRejected("wrong-token");
    }

    @Test
    void allowsInternalRequestWithValidToken() throws Exception {
        MockHttpServletRequest request = internalRequest(API_TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        boolean[] continued = {false};
        FilterChain chain = (servletRequest, servletResponse) -> continued[0] = true;

        filter.doFilter(request, response, chain);

        assertTrue(continued[0]);
        assertEquals(200, response.getStatus());
    }

    private void assertRejected(String token) throws Exception {
        MockHttpServletRequest request = internalRequest(token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        boolean[] continued = {false};
        FilterChain chain = (servletRequest, servletResponse) -> continued[0] = true;

        filter.doFilter(request, response, chain);

        assertFalse(continued[0]);
        assertEquals(401, response.getStatus());
    }

    private MockHttpServletRequest internalRequest(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/test");
        request.setServletPath("/internal/test");
        if (token != null) {
            request.addHeader(InternalApiTokenFilter.TOKEN_HEADER, token);
        }
        return request;
    }
}
