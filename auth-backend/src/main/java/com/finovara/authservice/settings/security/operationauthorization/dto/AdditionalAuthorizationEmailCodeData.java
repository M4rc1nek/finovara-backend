package com.finovara.authservice.settings.security.operationauthorization.dto;

import java.time.LocalDateTime;

public record AdditionalAuthorizationEmailCodeData(Integer code, LocalDateTime expiresAt) {
}
