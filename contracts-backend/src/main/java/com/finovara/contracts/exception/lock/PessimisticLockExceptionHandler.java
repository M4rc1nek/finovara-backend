package com.finovara.contracts.exception.lock;

import com.finovara.contracts.exception.ErrorResponseDto;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

@Slf4j
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PessimisticLockExceptionHandler {

    @ExceptionHandler({LockTimeoutException.class, PessimisticLockException.class, PessimisticLockingFailureException.class})
    public ResponseEntity<ErrorResponseDto> handlePessimisticLockTimeout(RuntimeException exception, WebRequest request) {
        String path = request.getDescription(false).replace("uri=", "");
        log.warn("Database lock wait timed out for request {}", path, exception);
        ErrorResponseDto body = new ErrorResponseDto(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                "The resource is currently being updated. Please retry shortly.",
                path
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }
}
