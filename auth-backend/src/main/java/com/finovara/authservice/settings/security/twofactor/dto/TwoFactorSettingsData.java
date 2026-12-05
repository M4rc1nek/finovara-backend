package com.finovara.authservice.settings.security.twofactor.dto;

import com.finovara.authservice.settings.security.SecuritySettings;

import java.time.LocalDateTime;

public record TwoFactorSettingsData(
        Long userId,
        String email,
        boolean enabled,
        String secret,
        String pendingSecret,
        LocalDateTime pendingExpiresAt,
        String backupCodes,
        int failedAttempts,
        LocalDateTime lockedUntil,
        Long lastUsedStep,
        Long version
) {
    public SecuritySettings toSettings() {
        return SecuritySettings.builder()
                .twoFactorEnabled(enabled)
                .twoFactorSecret(secret)
                .twoFactorPendingSecret(pendingSecret)
                .twoFactorPendingExpiresAt(pendingExpiresAt)
                .twoFactorBackupCodes(backupCodes)
                .twoFactorFailedAttempts(failedAttempts)
                .twoFactorLockedUntil(lockedUntil)
                .twoFactorLastUsedStep(lastUsedStep)
                .version(version)
                .build();
    }

    @Override
    public String toString() {
        return "TwoFactorSettingsData[userId=" + userId
                + ", email=" + email
                + ", enabled=" + enabled
                + ", secret=[REDACTED]"
                + ", pendingSecret=[REDACTED]"
                + ", pendingExpiresAt=" + pendingExpiresAt
                + ", backupCodes=[REDACTED]"
                + ", failedAttempts=" + failedAttempts
                + ", lockedUntil=" + lockedUntil
                + ", lastUsedStep=" + lastUsedStep
                + ", version=" + version + "]";
    }
}
