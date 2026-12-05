package com.finovara.authservice.settings.account.service.passwordpolicy.change;

import com.finovara.authservice.riskverification.service.RiskGuardService;
import com.finovara.authservice.settings.account.dto.passwordpolicy.ChangePasswordDto;
import com.finovara.authservice.settings.account.service.verification.CredentialValidationService;
import com.finovara.authservice.settings.security.operationauthorization.service.AdditionalAuthorizationService;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.user.authorization.dto.ConfirmAuthorizationCodeDto;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChangePasswordServiceTest {

    @Mock
    private UserManagerService userManagerService;

    @Mock
    private CredentialValidationService credentialValidationService;

    @Mock
    private PasswordUpdateService passwordUpdateService;
    @Mock
    private PasswordUpdateWriter passwordUpdateWriter;

    @Mock
    private AdditionalAuthorizationService additionalAuthorizationService;

    @Mock
    private AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Mock
    private RiskGuardService riskGuardService;

    @Mock
    private HttpServletRequest request;

    @InjectMocks private ChangePasswordOperations changePasswordOperations;
    private ChangePasswordService changePasswordService;

    private static final Long USER_ID = 1L;
    private static final String NEW_PASSWORD = "newPass123";
    private static final String CONFIRM_NEW_PASSWORD = "newPass123";
    private static final String OLD_PASSWORD = "oldPass123";
    private static final String USER_EMAIL = "user@test.com";
    private static final String AUTHORIZATION_CODE = "auth-code";
    private static final String RISK_SOURCE_EVENT_ID = "risk-event-id";

    private ChangePasswordDto changePasswordDto;
    private User user;
    private ConfirmAuthorizationCodeDto resolvedAuthorizationCode;
    private PreparedPasswordUpdate preparedUpdate;

    @BeforeEach
    void setUp() {
        changePasswordService = new ChangePasswordService(changePasswordOperations,
                additionalAuthorizationService, additionalAuthorizationCodeResolver);
        changePasswordDto = new ChangePasswordDto(NEW_PASSWORD, CONFIRM_NEW_PASSWORD, AUTHORIZATION_CODE, RISK_SOURCE_EVENT_ID);
        user = new User();
        user.setId(USER_ID);
        user.setPassword(OLD_PASSWORD);
        user.setEmail(USER_EMAIL);
        resolvedAuthorizationCode = mock(ConfirmAuthorizationCodeDto.class);
        preparedUpdate = new PreparedPasswordUpdate(USER_ID, "encoded-password", null);
    }

    @Nested
    class ChangePassword {

        @BeforeEach
        void setUp() {
            when(additionalAuthorizationCodeResolver.resolve(AUTHORIZATION_CODE)).thenReturn(resolvedAuthorizationCode);
        }

        @Test
        void shouldChangePasswordSuccessfullyWhenDataIsValid() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            when(passwordUpdateService.prepare(USER_ID, NEW_PASSWORD, request)).thenReturn(preparedUpdate);

            changePasswordService.changePassword(USER_ID, changePasswordDto, request);

            verify(userManagerService).getUserByIdOrThrow(USER_ID);
            verify(credentialValidationService).validateNewPassword(NEW_PASSWORD, CONFIRM_NEW_PASSWORD, OLD_PASSWORD);
            verify(passwordUpdateService).prepare(USER_ID, NEW_PASSWORD, request);
            verify(passwordUpdateWriter).update(preparedUpdate);
        }

        @Test
        void shouldConfirmAdditionalAuthorizationCodeWithResolvedCodeWhenChangingPassword() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);

            changePasswordService.changePassword(USER_ID, changePasswordDto, request);

            verify(additionalAuthorizationCodeResolver).resolve(AUTHORIZATION_CODE);
            verify(additionalAuthorizationService).confirmAdditionalAuthorizationCode(USER_ID, resolvedAuthorizationCode);
        }

        @Test
        void shouldPassOldPasswordFromUserToValidationWhenChangingPassword() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);

            changePasswordService.changePassword(USER_ID, changePasswordDto, request);

            verify(credentialValidationService).validateNewPassword(eq(NEW_PASSWORD), eq(CONFIRM_NEW_PASSWORD), eq(OLD_PASSWORD));
        }

        @Test
        void shouldUpdatePasswordWithSameUserInstanceReturnedByManagerWhenChangingPassword() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);

            changePasswordService.changePassword(USER_ID, changePasswordDto, request);

            verify(passwordUpdateService).prepare(USER_ID, NEW_PASSWORD, request);
        }

        @Test
        void shouldGuardAgainstRiskWithUserEmailAndSourceEventIdWhenChangingPassword() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);

            changePasswordService.changePassword(USER_ID, changePasswordDto, request);

            verify(riskGuardService).guard(USER_ID, RiskTriggerType.PASSWORD_CHANGED, USER_EMAIL, RISK_SOURCE_EVENT_ID, request);
        }

        @Test
        void shouldThrowExceptionWhenUserNotFound() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenThrow(new RequestedEntityNotFoundException("User not found"));

            assertThrows(RequestedEntityNotFoundException.class, () -> changePasswordService.changePassword(USER_ID, changePasswordDto, request));

            verifyNoInteractions(credentialValidationService);
            verifyNoInteractions(riskGuardService);
            verifyNoInteractions(passwordUpdateService);
        }

        @Test
        void shouldThrowExceptionWhenCredentialValidationFails() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            doThrow(new IllegalArgumentException("Passwords do not match"))
                    .when(credentialValidationService).validateNewPassword(NEW_PASSWORD, CONFIRM_NEW_PASSWORD, OLD_PASSWORD);

            assertThrows(IllegalArgumentException.class, () -> changePasswordService.changePassword(USER_ID, changePasswordDto, request));

            verifyNoInteractions(riskGuardService);
            verify(passwordUpdateService, never()).prepare(any(), any(), any());
        }

        @Test
        void shouldThrowExceptionWhenAdditionalAuthorizationCodeConfirmationFails() {
            doThrow(new IllegalArgumentException("Invalid authorization code"))
                    .when(additionalAuthorizationService).confirmAdditionalAuthorizationCode(USER_ID, resolvedAuthorizationCode);

            assertThrows(IllegalArgumentException.class, () -> changePasswordService.changePassword(USER_ID, changePasswordDto, request));

            verifyNoInteractions(userManagerService);
            verifyNoInteractions(credentialValidationService);
            verifyNoInteractions(riskGuardService);
            verifyNoInteractions(passwordUpdateService);
        }

        @Test
        void shouldThrowExceptionWhenRiskGuardFails() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            doThrow(new IllegalStateException("Risk detected"))
                    .when(riskGuardService).guard(USER_ID, RiskTriggerType.PASSWORD_CHANGED, USER_EMAIL, RISK_SOURCE_EVENT_ID, request);

            assertThrows(IllegalStateException.class, () -> changePasswordService.changePassword(USER_ID, changePasswordDto, request));

            verify(passwordUpdateService, never()).prepare(any(), any(), any());
        }

        @Test
        void shouldThrowExceptionWhenPasswordUpdateFails() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            doThrow(new IllegalStateException("Password update failed"))
                    .when(passwordUpdateWriter).update(any());

            assertThrows(IllegalStateException.class, () -> changePasswordService.changePassword(USER_ID, changePasswordDto, request));

            verify(credentialValidationService).validateNewPassword(NEW_PASSWORD, CONFIRM_NEW_PASSWORD, OLD_PASSWORD);
            verify(riskGuardService).guard(USER_ID, RiskTriggerType.PASSWORD_CHANGED, USER_EMAIL, RISK_SOURCE_EVENT_ID, request);
        }
    }

    @Nested
    class AuthorizationCodeResolution {

        @Test
        void shouldThrowExceptionWhenAuthorizationCodeResolverFails() {
            when(additionalAuthorizationCodeResolver.resolve(AUTHORIZATION_CODE))
                    .thenThrow(new IllegalArgumentException("Invalid authorization code format"));

            assertThrows(IllegalArgumentException.class, () -> changePasswordService.changePassword(USER_ID, changePasswordDto, request));

            verifyNoInteractions(additionalAuthorizationService);
            verifyNoInteractions(userManagerService);
            verifyNoInteractions(credentialValidationService);
            verifyNoInteractions(riskGuardService);
            verifyNoInteractions(passwordUpdateService);
        }
    }
}