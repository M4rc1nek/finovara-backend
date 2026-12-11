package com.finovara.authservice.settings.security.twofactor.dto;

import com.finovara.authservice.settings.security.SecuritySettings;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
class TwoFactorSettingsDataTest {

    @Nested
    class ToSettings {

        @Test
        void shouldMapAllTwoFactorSettingsWhenDataIsProvided() {
            LocalDateTime pendingExpiresAt = LocalDateTime.of(2026, 12, 10, 12, 0);
            LocalDateTime lockedUntil = LocalDateTime.of(2026, 12, 10, 13, 0);
            TwoFactorSettingsData data = new TwoFactorSettingsData(1L, "user@example.com", true,
                    "encrypted-secret", "pending-secret", pendingExpiresAt, "recovery-code-hashes",
                    2, lockedUntil, 3L, 4L);

            SecuritySettings result = data.toSettings();

            assertTrue(result.isTwoFactorEnabled());
            assertEquals("encrypted-secret", result.getTwoFactorSecret());
            assertEquals("pending-secret", result.getTwoFactorPendingSecret());
            assertEquals(pendingExpiresAt, result.getTwoFactorPendingExpiresAt());
            assertEquals("recovery-code-hashes", result.getTwoFactorBackupCodes());
            assertEquals(2, result.getTwoFactorFailedAttempts());
            assertEquals(lockedUntil, result.getTwoFactorLockedUntil());
            assertEquals(3L, result.getTwoFactorLastUsedStep());
            assertEquals(4L, result.getVersion());
        }
    }

    @Nested
    class ToString {

        @Test
        void shouldRedactAuthenticatorSecretsAndRecoveryCodesWhenRenderingToString() {
            TwoFactorSettingsData data = new TwoFactorSettingsData(1L, "user@example.com", true,
                    "encrypted-secret", "pending-secret", null, "recovery-code-hashes",
                    0, null, null, 1L);

            String rendered = data.toString();

            assertTrue(rendered.contains("[REDACTED]"));
            assertFalse(rendered.contains("encrypted-secret"));
            assertFalse(rendered.contains("pending-secret"));
            assertFalse(rendered.contains("recovery-code-hashes"));
        }
    }
}
