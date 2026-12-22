package com.finovara.apigateway.fallback;

import com.finovara.contracts.exception.ErrorResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;

@RestController
@Slf4j
public class FallbackCircuitBreakerController {

    @RequestMapping("/fallback/{service}")
    public ResponseEntity<ErrorResponseDto> fallback(@PathVariable String service, ServerWebExchange exchange) {
        Throwable cause = exchange.getAttribute(ServerWebExchangeUtils.CIRCUITBREAKER_EXECUTION_EXCEPTION_ATTR);
        log.warn("Circuit breaker fallback for service {}: {}", service, cause != null ? cause.getClass().getSimpleName() : "unknown cause");

        HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
        ErrorResponseDto body = new ErrorResponseDto(
                status.value(),
                status.getReasonPhrase(),
                "Service is temporarily unavailable. Please try again later.",
                "/fallback/" + service
        );
        return ResponseEntity.status(status).body(body);
    }
}
