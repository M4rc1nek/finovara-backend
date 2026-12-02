package com.finovara.authservice.settings.account.dto;

import java.time.LocalDateTime;

public record EmailChangeCodeData(Integer code, LocalDateTime expiresAt, String pendingEmail) {
}
