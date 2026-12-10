package com.finovara.authservice.settings.security.operationauthorization.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationRequest;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationSettingsResponse;
import com.finovara.authservice.util.confirmationpassword.service.PasswordValidator;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.contracts.user.authorization.dto.ConfirmAuthorizationCodeDto;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.exception.forbidden.InvalidPasswordException;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.outbox.OutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdditionalAuthorizationServiceTest {

    private static final Long USER_ID = 1L;
    private static final String IP_ADDRESS = "127.0.0.1";
    private static final String BROWSER = "Chrome";
    private static final String LOCATION = "Localhost";

    @Mock
    private SecuritySettingsManager securitySettingsManager;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private PasswordValidator passwordValidator;

    @Mock
    private SecuritySettings securitySettings;

    @Mock
    private OutboxService outboxService;
    @Mock
    private AdditionalAuthorizationWriter writer;

    private MockHttpServletRequest httpServletRequest;
    @InjectMocks private AdditionalAuthorizationService additionalAuthorizationService;

    @BeforeEach
    void setUp() {
        httpServletRequest = new MockHttpServletRequest();
        httpServletRequest.setRemoteAddr(IP_ADDRESS);
        httpServletRequest.addHeader("User-Agent", BROWSER + "/120.0");
    }

    @Nested
    class SaveAdditionalAuthorization {

        private ConfirmPasswordDto confirmPasswordDto;

        @BeforeEach
        void setUp() {
            confirmPasswordDto = new ConfirmPasswordDto("Password123");
        }

        @Test
        void shouldDisableAdditionalAuthorizationWhenEnabledFalse() {
            AdditionalAuthorizationRequest request = new AdditionalAuthorizationRequest(false, confirmPasswordDto);
            additionalAuthorizationService.saveAdditionalAuthorization(USER_ID, request, httpServletRequest);

            verify(passwordValidator, times(1)).validatePassword(USER_ID, confirmPasswordDto);
            verify(writer).disable(eq(USER_ID), any());
        }

        @Test
        void shouldPublishDisabledEventWhenEnabledFalse() {
            AdditionalAuthorizationRequest request = new AdditionalAuthorizationRequest(false, confirmPasswordDto);
            additionalAuthorizationService.saveAdditionalAuthorization(USER_ID, request, httpServletRequest);

            ArgumentCaptor<AccountChangeActivityEvent> eventCaptor = ArgumentCaptor.forClass(AccountChangeActivityEvent.class);
            verify(writer).disable(eq(USER_ID), eventCaptor.capture());

            AccountChangeActivityEvent publishedEvent = eventCaptor.getValue();
            assertEquals(AccountChangeActivityType.ADDITIONAL_AUTHORIZATION_DISABLED, publishedEvent.type());
            assertEquals(USER_ID, publishedEvent.userId());
            assertEquals(IP_ADDRESS, publishedEvent.ipAddress());
            assertEquals(BROWSER, publishedEvent.browser());
            assertEquals(LOCATION, publishedEvent.location());
        }

        @Test
        void shouldNotModifySecuritySettingsWhenEnabledTrue() {
            AdditionalAuthorizationRequest request = new AdditionalAuthorizationRequest(true, confirmPasswordDto);

            additionalAuthorizationService.saveAdditionalAuthorization(USER_ID, request, httpServletRequest);

            verify(passwordValidator, times(1)).validatePassword(USER_ID, confirmPasswordDto);
            verify(writer, never()).disable(any(), any());
        }

        @Test
        void shouldNotPublishAnyEventWhenEnabledTrue() {
            AdditionalAuthorizationRequest request = new AdditionalAuthorizationRequest(true, confirmPasswordDto);

            additionalAuthorizationService.saveAdditionalAuthorization(USER_ID, request, httpServletRequest);

            verifyNoInteractions(outboxService);
        }

        @Test
        void shouldThrowExceptionWhenPasswordValidationFails() {
            AdditionalAuthorizationRequest request = new AdditionalAuthorizationRequest(false, confirmPasswordDto);
            doThrow(new InvalidPasswordException("Invalid password")).when(passwordValidator).validatePassword(USER_ID, confirmPasswordDto);

            assertThrows(InvalidPasswordException.class, () -> additionalAuthorizationService.saveAdditionalAuthorization(USER_ID, request, httpServletRequest));

            verify(securitySettingsManager, never()).getSecuritySettingsByUserId(any());
            verifyNoInteractions(outboxService);
        }
    }

    @Nested
    class GetAdditionalAuthorizationSettings {

        @Test
        void shouldReturnEnabledTrueWhenAdditionalAuthorizationEnabled() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationEnabled()).thenReturn(true);

            AdditionalAuthorizationSettingsResponse response = additionalAuthorizationService.getAdditionalAuthorizationSettings(USER_ID);

            assertTrue(response.additionalAuthorizationEnabled());
        }

        @Test
        void shouldReturnEnabledFalseWhenAdditionalAuthorizationDisabled() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationEnabled()).thenReturn(false);

            AdditionalAuthorizationSettingsResponse response = additionalAuthorizationService.getAdditionalAuthorizationSettings(USER_ID);

            assertFalse(response.additionalAuthorizationEnabled());
        }
    }

    @Nested
    class RegenerateCode {

        private ConfirmPasswordDto confirmPasswordDto;

        @BeforeEach
        void setUp() {
            confirmPasswordDto = new ConfirmPasswordDto("Password123");
        }

        @Test
        void shouldRegenerateCodeWhenAdditionalAuthorizationEnabled() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationEnabled()).thenReturn(true);

            additionalAuthorizationService.regenerateCode(USER_ID, confirmPasswordDto);

            verify(passwordValidator, times(1)).validatePassword(USER_ID, confirmPasswordDto);
        }

        @Test
        void shouldThrowExceptionWhenAdditionalAuthorizationNotEnabled() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationEnabled()).thenReturn(false);

            assertThrows(InvalidPasswordException.class, () -> additionalAuthorizationService.regenerateCode(USER_ID, confirmPasswordDto));
        }

        @Test
        void shouldThrowExceptionWhenPasswordValidationFails() {
            doThrow(new InvalidPasswordException("Invalid password")).when(passwordValidator).validatePassword(USER_ID, confirmPasswordDto);

            assertThrows(InvalidPasswordException.class, () -> additionalAuthorizationService.regenerateCode(USER_ID, confirmPasswordDto));

            verify(securitySettingsManager, never()).getSecuritySettingsByUserId(any());
        }
    }

    @Nested
    class VisibleAdditionalAuthorization {

        @Test
        void shouldReturnTrueWhenAdditionalAuthorizationVisible() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationVisible()).thenReturn(true);

            Boolean result = additionalAuthorizationService.visibleAdditionalAuthorization(USER_ID);

            assertTrue(result);
        }

        @Test
        void shouldReturnFalseWhenAdditionalAuthorizationNotVisible() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationVisible()).thenReturn(false);

            Boolean result = additionalAuthorizationService.visibleAdditionalAuthorization(USER_ID);

            assertFalse(result);
        }
    }

    @Nested
    class ConfirmAdditionalAuthorizationCode {

        @Test
        void shouldReturnWithoutValidationWhenAdditionalAuthorizationDisabled() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationEnabled()).thenReturn(false);

            additionalAuthorizationService.confirmAdditionalAuthorizationCode(USER_ID, null);

            verify(passwordEncoder, never()).matches(any(), any());
        }

        @Test
        void shouldThrowExceptionWhenDtoIsNullAndAuthorizationIsEnabled() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationEnabled()).thenReturn(true);

            assertThrows(InvalidPasswordException.class, () -> additionalAuthorizationService.confirmAdditionalAuthorizationCode(USER_ID, null));

            verify(writer).setVisible(USER_ID, true);
            verify(writer, never()).setVisible(USER_ID, false);
        }

        @Test
        void shouldThrowExceptionWhenCodeIsNullAndAuthorizationIsEnabled() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationEnabled()).thenReturn(true);
            ConfirmAuthorizationCodeDto dto = new ConfirmAuthorizationCodeDto(null);

            assertThrows(InvalidPasswordException.class, () -> additionalAuthorizationService.confirmAdditionalAuthorizationCode(USER_ID, dto));

            verify(writer).setVisible(USER_ID, true);
        }

        @Test
        void shouldThrowExceptionWhenCodeDoesNotMatch() {
            when(securitySettingsManager.getSecuritySettingsByUserId(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.isAdditionalAuthorizationEnabled()).thenReturn(true);
            when(securitySettings.getAdditionalAuthorizationCode()).thenReturn("encodedCode");
            ConfirmAuthorizationCodeDto dto = new ConfirmAuthorizationCodeDto("123456");
            when(passwordEncoder.matches("123456", "encodedCode")).thenReturn(false);

            assertThrows(InvalidPasswordException.class, () -> additionalAuthorizationService.confirmAdditionalAuthorizationCode(USER_ID, dto));

            verify(writer).setVisible(USER_ID, true);
        }
    }
}
