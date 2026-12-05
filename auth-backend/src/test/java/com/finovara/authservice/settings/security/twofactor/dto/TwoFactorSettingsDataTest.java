package com.finovara.authservice.settings.security.twofactor.dto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TwoFactorSettingsDataTest {

    @Test
    void shouldRedactAuthenticatorSecretsAndRecoveryCodesFromToString() {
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
