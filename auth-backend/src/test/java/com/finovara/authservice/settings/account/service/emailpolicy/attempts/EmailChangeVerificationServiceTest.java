package com.finovara.authservice.settings.account.service.emailpolicy.attempts;

import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.account.dto.EmailChangeCodeData;
import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.repository.AccountSettingsRepository;
import com.finovara.authservice.settings.account.service.emailpolicy.attempts.EmailChangeCodeWriter;
import com.finovara.authservice.util.attempts.VerificationCodeAttemptsTemplate;
import com.finovara.authservice.util.attempts.VerificationCodeVerifier;
import com.finovara.authservice.util.attempts.properties.VerificationCodeProperties;
import com.finovara.authservice.util.authorization.generator.SecretGenerator;
import com.finovara.authservice.util.settings.account.AccountSettingsManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class EmailChangeVerificationServiceTest {

    @Mock private SecretGenerator secretGenerator;
    @Mock private VerificationCodeVerifier verificationCodeVerifier;
    @Mock private VerificationCodeAttemptsTemplate attemptsTemplate;
    @Mock private AccountSettingsRepository accountSettingsRepository;
    @Mock private AccountSettingsManager accountSettingsManager;
    @Mock private EmailChangeCodeWriter codeWriter;
    @Mock private VerificationCodeProperties properties;
    @Mock private AccountSettings settings;
    @InjectMocks private EmailChangeVerificationService service;

    @Nested
    class GenerateCode {
        @Test
        void shouldGenerateCodeWhenRequestingEmailChangeVerification() {
            when(secretGenerator.generateSecureCode()).thenReturn(123456);

            int result = service.generateCode();

            assertEquals(123456, result);
        }

        @Test
        void shouldDelegateCodePersistenceToWriterWhenSavingVerificationCode() {
            when(properties.getCodeExpirationMinutes()).thenReturn(15);

            service.saveCode(1L, "new@example.com", 123456);

            verify(codeWriter).saveCode(eq(1L), eq("new@example.com"), anyInt(), any());
        }
    }

    @Nested
    class VerifyCodeOrThrow {
        @BeforeEach
        void setUp() {
            when(properties.getMaxAttempts()).thenReturn(3);
            when(properties.getAttemptsExpirationMinutes()).thenReturn(10);
        }

        @Test
        void shouldDelegateVerificationWhenCodeIsProvided() {
            when(accountSettingsRepository.findEmailChangeCodeByUserId(1L))
                    .thenReturn(Optional.of(new EmailChangeCodeData(123456, null, "pending@example.com")));
            service.verifyCodeOrThrow(1L, 123456);

            verify(verificationCodeVerifier).verifyAttemptsOrThrow(any(), any(), eq(123456), any(), any());
        }

        @Test
        void shouldThrowExceptionWhenVerifierRejectsCode() {
            when(accountSettingsRepository.findEmailChangeCodeByUserId(1L))
                    .thenReturn(Optional.of(new EmailChangeCodeData(123456, null, "pending@example.com")));
            doThrow(new IllegalArgumentException()).when(verificationCodeVerifier)
                    .verifyAttemptsOrThrow(any(), any(), any(), any(), any());

            assertThrows(IllegalArgumentException.class, () -> service.verifyCodeOrThrow(1L, 123456));
        }
    }

    @Nested
    class CurrentAttemptsAndRemoval {
        @Test
        void shouldReturnCurrentAttemptsWhenRequested() {
            AttemptsDto attempts = new AttemptsDto(1, 2, 3);
            when(properties.getMaxAttempts()).thenReturn(3);
            when(properties.getAttemptsExpirationMinutes()).thenReturn(10);
            when(accountSettingsRepository.getEmailChangeAttemptsByUserId(1L)).thenReturn(1);
            when(attemptsTemplate.getCurrent(any(), eq(1))).thenReturn(attempts);

            assertEquals(attempts, service.getCurrentAttempts(1L));
        }

        @Test
        void shouldClearEmailChangeStateWhenRemovingCode() {
            service.removeCode(settings);

            verify(settings).setEmailChangeCode(null);
            verify(settings).setEmailChangeCodeExpiresAt(null);
            verify(settings).setPendingEmail(null);
            verify(settings).setEmailChangeAttempts(0);
            verify(accountSettingsRepository).save(settings);
        }
    }
}
