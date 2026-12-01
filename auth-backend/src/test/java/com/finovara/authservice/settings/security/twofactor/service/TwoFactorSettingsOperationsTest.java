package com.finovara.authservice.settings.security.twofactor.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorStatusDto;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorStatusResponse;
import com.finovara.authservice.settings.security.twofactor.service.code.AuthenticatorCredentialService;
import com.finovara.authservice.settings.security.twofactor.service.code.TwoFactorCodeVerificationService;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.clientdata.browser.UserBrowser;
import com.finovara.contracts.user.clientdata.ip.ClientIp;
import com.finovara.contracts.user.clientdata.location.UserLocation;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TwoFactorSettingsOperationsTest {

    private static final Long USER_ID = 42L;
    private static final String CODE = "123456";
    private static final String SECRET = "authenticator-secret";
    private static final String IP_ADDRESS = "192.168.0.10";
    private static final String BROWSER = "Chrome";
    private static final String LOCATION = "Warsaw, Poland";

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthenticatorCredentialService authenticatorCredentialService;

    @Mock
    private TwoFactorCodeVerificationService codeVerificationService;

    @Mock
    private OutboxService outboxService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private User user;

    @Mock
    private SecuritySettings settings;

    private TwoFactorSettingsOperations operations;
    private MockedStatic<ClientIp> clientIpMockedStatic;
    private MockedStatic<UserBrowser> userBrowserMockedStatic;
    private MockedStatic<UserLocation> userLocationMockedStatic;

    @BeforeEach
    void setUp() {
        operations = new TwoFactorSettingsOperations(
                userRepository, authenticatorCredentialService, codeVerificationService, outboxService);
    }

    @AfterEach
    void tearDown() {
        if (clientIpMockedStatic != null) {
            clientIpMockedStatic.close();
        }
        if (userBrowserMockedStatic != null) {
            userBrowserMockedStatic.close();
        }
        if (userLocationMockedStatic != null) {
            userLocationMockedStatic.close();
        }
    }

    @Test
    void shouldPublishEnabledActivityAfterValidCode() {
        stubUserWithSecuritySettingsForUpdate();
        mockClientData();
        when(settings.getTwoFactorPendingSecret()).thenReturn("encrypted-pending-secret");
        when(settings.getTwoFactorPendingExpiresAt()).thenReturn(LocalDateTime.now().plusMinutes(5));
        when(authenticatorCredentialService.decryptAuthenticatorSecret("encrypted-pending-secret")).thenReturn(SECRET);
        when(codeVerificationService.verifyAuthenticatorCode(settings, SECRET, CODE)).thenReturn(true);
        when(authenticatorCredentialService.generateRecoveryCodes()).thenReturn(List.of("recovery-code"));
        when(authenticatorCredentialService.encryptAuthenticatorSecret(SECRET)).thenReturn("encrypted-secret");
        when(codeVerificationService.hashRecoveryCodes(List.of("recovery-code"))).thenReturn("hashed-recovery-code");

        assertTrue(operations.enableTwoFactor(USER_ID, CODE, request).isPresent());

        assertPublishedActivity(AccountChangeActivityType.TWO_FACTOR_ENABLED);
    }

    @Test
    void shouldLoadTwoFactorStatusUsingDto() {
        when(userRepository.findTwoFactorStatusByUserId(USER_ID))
                .thenReturn(Optional.of(new TwoFactorStatusDto(true, "hash-1\nhash-2")));
        when(codeVerificationService.getRemainingRecoveryCodeCount("hash-1\nhash-2")).thenReturn(2);

        assertEquals(new TwoFactorStatusResponse(true, 2), operations.getTwoFactorStatus(USER_ID));
    }

    @Test
    void shouldPublishDisabledActivityAfterValidCode() {
        stubUserWithSecuritySettingsForUpdate();
        mockClientData();
        when(settings.isTwoFactorEnabled()).thenReturn(true);
        when(codeVerificationService.isLocked(settings)).thenReturn(false);
        when(settings.getTwoFactorSecret()).thenReturn("encrypted-secret");
        when(authenticatorCredentialService.decryptAuthenticatorSecret("encrypted-secret")).thenReturn(SECRET);
        when(codeVerificationService.verifyAuthenticatorCode(settings, SECRET, CODE)).thenReturn(true);

        assertTrue(operations.disableTwoFactor(USER_ID, CODE, request));

        assertPublishedActivity(AccountChangeActivityType.TWO_FACTOR_DISABLED);
    }

    @Test
    void shouldNotPublishActivityWhenDisableCodeIsInvalid() {
        stubUserWithSecuritySettingsForUpdate();
        when(settings.isTwoFactorEnabled()).thenReturn(true);
        when(codeVerificationService.isLocked(settings)).thenReturn(false);
        when(settings.getTwoFactorSecret()).thenReturn("encrypted-secret");
        when(authenticatorCredentialService.decryptAuthenticatorSecret("encrypted-secret")).thenReturn(SECRET);
        when(codeVerificationService.verifyAuthenticatorCode(settings, SECRET, CODE)).thenReturn(false);
        when(codeVerificationService.verifyAndConsumeRecoveryCode(settings, CODE)).thenReturn(false);

        assertFalse(operations.disableTwoFactor(USER_ID, CODE, request));

        verify(outboxService, never()).save(eq("User"), eq(USER_ID.toString()), eq("account.changed"), org.mockito.ArgumentMatchers.any());
    }

    private void mockClientData() {
        clientIpMockedStatic = mockStatic(ClientIp.class);
        userBrowserMockedStatic = mockStatic(UserBrowser.class);
        userLocationMockedStatic = mockStatic(UserLocation.class);

        clientIpMockedStatic.when(() -> ClientIp.getClientIpAddress(request)).thenReturn(IP_ADDRESS);
        userBrowserMockedStatic.when(() -> UserBrowser.getBrowser(request)).thenReturn(BROWSER);
        userLocationMockedStatic.when(() -> UserLocation.getLocationFromIp(IP_ADDRESS)).thenReturn(LOCATION);
    }

    private void stubUserWithSecuritySettingsForUpdate() {
        when(userRepository.findWithSecuritySettingsByIdForUpdate(USER_ID)).thenReturn(Optional.of(user));
        when(user.getSecuritySettings()).thenReturn(settings);
    }

    private void assertPublishedActivity(AccountChangeActivityType expectedType) {
        ArgumentCaptor<AccountChangeActivityEvent> eventCaptor = ArgumentCaptor.forClass(AccountChangeActivityEvent.class);
        verify(outboxService).save(eq("User"), eq(USER_ID.toString()), eq("account.changed"), eventCaptor.capture());

        AccountChangeActivityEvent event = eventCaptor.getValue();
        assertEquals(USER_ID, event.userId());
        assertEquals(expectedType, event.type());
        assertEquals(BROWSER, event.browser());
        assertEquals(IP_ADDRESS, event.ipAddress());
        assertEquals(LOCATION, event.location());
        assertNotNull(event.occurredAt());
    }
}
