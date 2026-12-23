package com.finovara.contracts.internal;

import feign.RequestTemplate;
import feign.RequestInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InternalApiConfigTest {

    private static final String API_TOKEN = "test-internal-api-token";

    @Test
    void addsInternalTokenOnlyToInternalPaths() {
        var context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("test", Map.of("internal.api-token", API_TOKEN)));
        context.register(InternalApiConfig.class);
        context.refresh();

        try {
            var interceptor = context.getBean(RequestInterceptor.class);
            RequestTemplate internalRequest = new RequestTemplate().uri("/internal/x");
            RequestTemplate publicRequest = new RequestTemplate().uri("/api/x");

            interceptor.apply(internalRequest);
            interceptor.apply(publicRequest);

            assertEquals(
                    API_TOKEN,
                    internalRequest.headers().get(InternalApiTokenFilter.TOKEN_HEADER).iterator().next());
            assertNull(publicRequest.headers().get(InternalApiTokenFilter.TOKEN_HEADER));
        } finally {
            context.close();
        }
    }

    @Test
    void rejectsBlankInternalToken() {
        var context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("test", Map.of("internal.api-token", "  ")));
        context.register(InternalApiConfig.class);

        assertThrows(BeanCreationException.class, context::refresh);
        context.close();
    }
}
