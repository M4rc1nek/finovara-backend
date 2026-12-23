package com.finovara.contracts.internal;

import feign.RequestInterceptor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InternalApiConfig implements InitializingBean {

    @Value("${internal.api-token:}")
    private String apiToken;

    @Override
    public void afterPropertiesSet() {
        if (apiToken == null || apiToken.isBlank()) {
            throw new IllegalStateException("The internal.api-token property must be configured");
        }
    }

    @Bean
    public RequestInterceptor internalApiTokenRequestInterceptor() {
        return template -> {
            if (template.path().startsWith("/internal/")) {
                template.removeHeader(InternalApiTokenFilter.TOKEN_HEADER);
                template.header(InternalApiTokenFilter.TOKEN_HEADER, apiToken);
            }
        };
    }

    @Bean
    public InternalApiTokenFilter internalApiTokenFilter() {
        return new InternalApiTokenFilter(apiToken);
    }
}
