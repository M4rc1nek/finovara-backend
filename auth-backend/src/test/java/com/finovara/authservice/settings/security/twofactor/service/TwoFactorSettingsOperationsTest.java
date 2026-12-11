package com.finovara.authservice.settings.security.twofactor.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorSettingsData;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorStatusDto;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorStatusResponse;
import com.finovara.authservice.settings.security.twofactor.service.code.AuthenticatorCredentialService;
import com.finovara.authservice.settings.security.twofactor.service.code.TwoFactorCodeVerificationService;
import com.finovara.authservice.exception.unauthorized.InvalidCredentialsException;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TwoFactorSettingsOperationsTest {

    private static final Long USER_ID = 42L;
    private static final String CODE = "123456";
    private static final String SECRET = "authenticator-secret";

    @Mock private UserRepository userRepository;
    @Mock private AuthenticatorCredentialService authenticatorCredentialService;
    @Mock private TwoFactorCodeVerificationService codeVerificationService;
    @Mock private TwoFactorSettingsWriter writer;
    private MockHttpServletRequest request;

    @InjectMocks private TwoFactorSettingsOperations operations;

    @BeforeEach
    void setUp() {
        request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("User-Agent", "Chrome/120.0");
    }

    @Nested
    class GetTwoFactorStatus {

    @Test
    void shouldLoadTwoFactorStatusUsingDtoWhenSettingsAreAvailable() {
        when(userRepository.findTwoFactorStatusByUserId(USER_ID))
                .thenReturn(Optional.of(new TwoFactorStatusDto(true, "hash-1\nhash-2")));
        when(codeVerificationService.getRemainingRecoveryCodeCount("hash-1\nhash-2")).thenReturn(2);

        assertEquals(new TwoFactorStatusResponse(true, 2), operations.getTwoFactorStatus(USER_ID));
    }
    }

    @Nested
    class UpdateTwoFactorSettings {

    @Test
    void shouldPublishEnabledActivityAfterValidCodeWhenEnablingTwoFactor() {
        stubSettings(false, null, "encrypted-pending-secret", LocalDateTime.now().plusMinutes(5));
        when(authenticatorCredentialService.decryptAuthenticatorSecret("encrypted-pending-secret")).thenReturn(SECRET);
        when(codeVerificationService.verifyAuthenticatorCode(any(SecuritySettings.class), eq(SECRET), eq(CODE))).thenReturn(true);
        when(authenticatorCredentialService.generateRecoveryCodes()).thenReturn(List.of("recovery-code"));
        when(authenticatorCredentialService.encryptAuthenticatorSecret(SECRET)).thenReturn("encrypted-secret");
        when(codeVerificationService.hashRecoveryCodes(List.of("recovery-code"))).thenReturn("hashed-recovery-code");
        when(writer.updateStateIfUnchanged(eq(USER_ID), any(TwoFactorSettingsData.class), any(SecuritySettings.class), any())).thenReturn(true);

        assertNotNull(operations.enableTwoFactor(USER_ID, CODE, request));
        assertPublishedActivity(AccountChangeActivityType.TWO_FACTOR_ENABLED);
    }

    @Test
    void shouldPublishDisabledActivityAfterValidCodeWhenDisablingTwoFactor() {
        stubSettings(true, "encrypted-secret", null, null);
        when(codeVerificationService.isLocked(any(SecuritySettings.class))).thenReturn(false);
        when(authenticatorCredentialService.decryptAuthenticatorSecret("encrypted-secret")).thenReturn(SECRET);
        when(codeVerificationService.verifyAuthenticatorCode(any(SecuritySettings.class), eq(SECRET), eq(CODE))).thenReturn(true);
        when(writer.updateStateIfUnchanged(eq(USER_ID), any(TwoFactorSettingsData.class), any(SecuritySettings.class), any())).thenReturn(true);

        operations.disableTwoFactor(USER_ID, CODE, request);
        assertPublishedActivity(AccountChangeActivityType.TWO_FACTOR_DISABLED);
    }

    @Test
    void shouldThrowExceptionWhenDisableCodeIsInvalid() {
        stubSettings(true, "encrypted-secret", null, null);
        when(codeVerificationService.isLocked(any(SecuritySettings.class))).thenReturn(false);
        when(authenticatorCredentialService.decryptAuthenticatorSecret("encrypted-secret")).thenReturn(SECRET);
        when(codeVerificationService.verifyAuthenticatorCode(any(SecuritySettings.class), eq(SECRET), eq(CODE))).thenReturn(false);
        when(codeVerificationService.verifyAndConsumeRecoveryCode(any(SecuritySettings.class), eq(CODE))).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> operations.disableTwoFactor(USER_ID, CODE, request));
        verify(writer).updateStateIfUnchanged(eq(USER_ID), any(TwoFactorSettingsData.class), any(SecuritySettings.class), eq(null));
    }

    private void stubSettings(boolean enabled, String secret, String pendingSecret, LocalDateTime expiresAt) {
        when(userRepository.findTwoFactorSettingsByUserId(USER_ID)).thenReturn(Optional.of(
                new TwoFactorSettingsData(USER_ID, "user@example.com", enabled, secret, pendingSecret,
                        expiresAt, null, 0, null, null, 1L)));
    }

    private void assertPublishedActivity(AccountChangeActivityType expectedType) {
        ArgumentCaptor<AccountChangeActivityEvent> event = ArgumentCaptor.forClass(AccountChangeActivityEvent.class);
        verify(writer).updateStateIfUnchanged(eq(USER_ID), any(TwoFactorSettingsData.class), any(SecuritySettings.class), event.capture());
        assertEquals(USER_ID, event.getValue().userId());
        assertEquals(expectedType, event.getValue().type());
        assertEquals("Chrome", event.getValue().browser());
        assertEquals("127.0.0.1", event.getValue().ipAddress());
        assertEquals("Localhost", event.getValue().location());
        assertNotNull(event.getValue().occurredAt());
    }
    }
}
