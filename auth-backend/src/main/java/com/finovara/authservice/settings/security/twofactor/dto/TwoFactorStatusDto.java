package com.finovara.authservice.settings.security.twofactor.dto;

public record TwoFactorStatusDto(boolean twoFactorEnabled, String twoFactorBackupCodes) {
}
