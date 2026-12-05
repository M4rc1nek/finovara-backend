package com.finovara.authservice.settings.security.twofactor.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorSettingsData;
import com.finovara.authservice.settings.security.twofactor.service.code.TwoFactorCodeVerificationService;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.outbox.OutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TwoFactorSettingsWriterTest {

    @Mock private SecuritySettingsManager settingsManager;
    @Mock private SecuritySettingsRepository settingsRepository;
    @Mock private UserManagerService userManagerService;
    @Mock private TwoFactorCodeVerificationService codeVerificationService;
    @Mock private OutboxService outboxService;
    @InjectMocks private TwoFactorSettingsWriter writer;

    @Nested
    class ClearPendingSetup {

        @Test
        void shouldNotClearPendingSetupWhenStateChangedSinceItWasRead() {
            SecuritySettings settings = SecuritySettings.builder()
                    .twoFactorPendingSecret("new-secret")
                    .build();
            TwoFactorSettingsData expected = new TwoFactorSettingsData(1L, "user@example.com", false,
                    null, "old-secret", null, null, 0, null, null, 1L);
            when(settingsManager.getSecuritySettingsForUpdateOrThrow(1L)).thenReturn(settings);

            writer.clearPendingSetupIfUnchanged(1L, expected);

            verifyNoInteractions(settingsRepository);
        }
    }

    @Nested
    class UpdateTwoFactorState {

        private SecuritySettings settings;
        private SecuritySettings evaluated;
        private TwoFactorSettingsData expected;

        @BeforeEach
        void setUp() {
            settings = SecuritySettings.builder()
                    .twoFactorEnabled(true)
                    .twoFactorSecret("same-secret")
                    .twoFactorFailedAttempts(0)
                    .version(2L)
                    .build();
            when(settingsManager.getSecuritySettingsForUpdateOrThrow(1L)).thenReturn(settings);
            evaluated = SecuritySettings.builder()
                    .twoFactorEnabled(true)
                    .twoFactorSecret("same-secret")
                    .twoFactorFailedAttempts(1)
                    .build();
            expected = new TwoFactorSettingsData(1L, "user@example.com", true,
                    "same-secret", null, null, null, 0, null, null, 1L);
        }

        @Test
        void shouldAllowTwoFactorUpdateWhenAnUnrelatedWriteChangesTheVersion() {
            assertTrue(writer.updateStateIfUnchanged(1L, expected, evaluated, null));

            verifyNoInteractions(codeVerificationService);
            verify(settingsRepository).save(settings);
            InOrder order = inOrder(userManagerService, settingsManager);
            order.verify(userManagerService).getUserByIdForUpdateOrThrow(1L);
            order.verify(settingsManager).getSecuritySettingsForUpdateOrThrow(1L);
        }
    }
}
