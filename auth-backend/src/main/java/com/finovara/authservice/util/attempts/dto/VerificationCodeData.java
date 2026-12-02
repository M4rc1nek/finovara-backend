package com.finovara.authservice.util.attempts.dto;

import java.time.LocalDateTime;

public record VerificationCodeData(Integer code, LocalDateTime expiresAt) {
}
