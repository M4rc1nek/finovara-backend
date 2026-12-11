package com.finovara.authservice.settings.account.service.emailpolicy.change;

import com.finovara.authservice.riskverification.service.RiskGuardService;
import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.account.dto.emailpolicy.EmailChangeConfirmDto;
import com.finovara.authservice.settings.account.dto.emailpolicy.EmailChangeRequestDto;
import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.dto.EmailChangeCodeData;
import com.finovara.authservice.settings.account.service.emailpolicy.attempts.EmailChangeVerificationService;
import com.finovara.authservice.settings.account.service.verification.CredentialValidationService;
import com.finovara.authservice.settings.account.service.verification.VerificationCodeEmailSender;
import com.finovara.authservice.exception.badrequest.VerificationCodeAlreadyUsedException;
import com.finovara.authservice.settings.security.operationauthorization.service.AdditionalAuthorizationService;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.confirmationpassword.service.PasswordValidator;
import com.finovara.authservice.util.email.EmailDomainValidator;
import com.finovara.authservice.util.settings.account.AccountSettingsManager;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;


@ExtendWith(MockitoExtension.class)
class EmailChangeServiceTest {

    private static final Long USER_ID = 1L;
    private static final String NEW_EMAIL = "new@test.com";
    private static final String USER_EMAIL = "current@test.com";
    private static final String PASSWORD = "password";
    private static final String AUTH_CODE = "1563292";
    private static final int VERIFICATION_CODE = 123456;
    private static final String RISK_SOURCE_EVENT_ID = "risk-event-id";

    @Mock
    private UserManagerService userManagerService;

    @Mock
    private CredentialValidationService credentialValidationService;

    @Mock
    private EmailChangeVerificationService emailChangeVerificationService;

    @Mock
    private VerificationCodeEmailSender verificationCodeEmailSender;

    @Mock
    private PasswordValidator passwordValidator;

    @Mock
    private EmailUpdateService emailUpdateService;

    @Mock
    private AccountSettingsManager accountSettingsManager;

    @Mock
    private EmailDomainValidator emailDomainValidator;

    @Mock
    private AdditionalAuthorizationService additionalAuthorizationService;

    @Mock
    private RiskGuardService riskGuardService;

    @Mock
    private HttpServletRequest request;

    @InjectMocks private EmailChangeWriter emailChangeWriter;
    private EmailChangeService emailChangeService;

    private User user;

    private AccountSettings settings;

    @BeforeEach
    void setUp() {
        emailChangeService = new EmailChangeService(userManagerService, credentialValidationService, passwordValidator,
                emailDomainValidator, emailChangeWriter, emailChangeVerificationService, riskGuardService,
                additionalAuthorizationService, new AdditionalAuthorizationCodeResolver());
        user = mock(User.class);
        settings = mock(AccountSettings.class);
    }

    @Nested
    class RequestEmailChange {

        @Test
        void shouldThrowExceptionWhenAdditionalAuthorizationFails() {
            EmailChangeRequestDto dto = new EmailChangeRequestDto(AUTH_CODE, NEW_EMAIL, PASSWORD);
            doThrow(new RuntimeException("invalid authorization"))
                    .when(additionalAuthorizationService)
                    .confirmAdditionalAuthorizationCode(eq(USER_ID), any());

            assertThatThrownBy(() -> emailChangeService.requestEmailChange(USER_ID, dto))
                    .isInstanceOf(RuntimeException.class);
            verify(userManagerService, never()).getUserByIdOrThrow(any());
        }

        @Test
        void shouldThrowExceptionWhenEmailValidationFails() {
            EmailChangeRequestDto dto = new EmailChangeRequestDto(AUTH_CODE, NEW_EMAIL, PASSWORD);
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            doThrow(new RuntimeException("email already used"))
                    .when(credentialValidationService).validateEmailChange(user, NEW_EMAIL);

            assertThatThrownBy(() -> emailChangeService.requestEmailChange(USER_ID, dto))
                    .isInstanceOf(RuntimeException.class);
            verify(verificationCodeEmailSender, never()).sendEmailChangeCode(any(), any(), anyInt());
        }

        @Test
        void shouldThrowExceptionWhenAuthorizationFails() {
            EmailChangeRequestDto dto = new EmailChangeRequestDto(AUTH_CODE, NEW_EMAIL, PASSWORD);
            doThrow(new RuntimeException("invalid authorization"))
                    .when(additionalAuthorizationService)
                    .confirmAdditionalAuthorizationCode(eq(USER_ID), any());

            assertThatThrownBy(() -> emailChangeService.requestEmailChange(USER_ID, dto))
                    .isInstanceOf(RuntimeException.class);
            verifyNoInteractions(verificationCodeEmailSender);
        }
    }

    @Nested
    class ConfirmEmailChange {

        @Test
        void shouldUpdateEmailWhenCodeAndPasswordAreValid() {
            EmailChangeConfirmDto dto = new EmailChangeConfirmDto(VERIFICATION_CODE, AUTH_CODE, RISK_SOURCE_EVENT_ID);
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            when(user.getEmail()).thenReturn(USER_EMAIL);
            when(emailChangeVerificationService.verifyCodeOrThrow(USER_ID, VERIFICATION_CODE))
                    .thenReturn(new EmailChangeCodeData(VERIFICATION_CODE, null, NEW_EMAIL));
            when(emailChangeVerificationService.getCurrentAttempts(USER_ID)).thenReturn(new AttemptsDto(0, 5, 5));
            when(userManagerService.getUserByIdForUpdateOrThrow(USER_ID)).thenReturn(user);
            when(accountSettingsManager.getAccountSettingsForUpdateByUserId(USER_ID)).thenReturn(settings);
            when(settings.getEmailChangeCode()).thenReturn(VERIFICATION_CODE);
            when(settings.getPendingEmail()).thenReturn(NEW_EMAIL);

            AttemptsDto result = emailChangeService.confirmEmailChange(USER_ID, dto, request);

            assertThat(result.remaining()).isEqualTo(5);
            verify(emailChangeVerificationService).verifyCodeOrThrow(USER_ID, VERIFICATION_CODE);
            verify(riskGuardService).guard(USER_ID, RiskTriggerType.EMAIL_CHANGED, USER_EMAIL, RISK_SOURCE_EVENT_ID, request);
            verify(emailUpdateService).updateEmail(eq(user), eq(NEW_EMAIL), any());
        }

        @Test
        void shouldThrowExceptionWhenVerificationFailsBeforeRiskChecks() {
            EmailChangeConfirmDto dto = new EmailChangeConfirmDto(VERIFICATION_CODE, AUTH_CODE, RISK_SOURCE_EVENT_ID);
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            doThrow(new RuntimeException("invalid code"))
                    .when(emailChangeVerificationService)
                    .verifyCodeOrThrow(USER_ID, VERIFICATION_CODE);

            assertThatThrownBy(() -> emailChangeService.confirmEmailChange(USER_ID, dto, request))
                    .isInstanceOf(RuntimeException.class);
            verifyNoInteractions(riskGuardService);
            verify(emailUpdateService, never()).updateEmail(any(), any(), any());
        }

        @Test
        void shouldThrowExceptionWhenAdditionalAuthorizationFails() {
            EmailChangeConfirmDto dto = new EmailChangeConfirmDto(VERIFICATION_CODE, AUTH_CODE, RISK_SOURCE_EVENT_ID);
            doThrow(new RuntimeException("invalid authorization"))
                    .when(additionalAuthorizationService)
                    .confirmAdditionalAuthorizationCode(eq(USER_ID), any());

            assertThatThrownBy(() -> emailChangeService.confirmEmailChange(USER_ID, dto, request))
                    .isInstanceOf(RuntimeException.class);
            verify(userManagerService, never()).getUserByIdOrThrow(any());
        }

        @Test
        void shouldThrowExceptionWhenEmailCodeVerificationFailsBeforePersistence() {
            EmailChangeConfirmDto dto = new EmailChangeConfirmDto(VERIFICATION_CODE, AUTH_CODE, RISK_SOURCE_EVENT_ID);
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            doThrow(new RuntimeException("invalid code"))
                    .when(emailChangeVerificationService)
                    .verifyCodeOrThrow(USER_ID, VERIFICATION_CODE);

            assertThatThrownBy(() -> emailChangeService.confirmEmailChange(USER_ID, dto, request))
                    .isInstanceOf(RuntimeException.class);
            verify(emailUpdateService, never()).updateEmail(any(), any(), any());
        }

        @Test
        void shouldThrowExceptionWhenRiskGuardFails() {
            EmailChangeConfirmDto dto = new EmailChangeConfirmDto(VERIFICATION_CODE, AUTH_CODE, RISK_SOURCE_EVENT_ID);
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            when(user.getEmail()).thenReturn(USER_EMAIL);
            doThrow(new RuntimeException("risk detected"))
                    .when(riskGuardService)
                    .guard(USER_ID, RiskTriggerType.EMAIL_CHANGED, USER_EMAIL, RISK_SOURCE_EVENT_ID, request);

            assertThatThrownBy(() -> emailChangeService.confirmEmailChange(USER_ID, dto, request))
                    .isInstanceOf(RuntimeException.class);
            verify(emailChangeVerificationService, never()).removeCode(any());
            verify(emailUpdateService, never()).updateEmail(any(), any(), any());
        }

        @Test
        void shouldThrowExceptionWhenCodeWasVerifiedBeforeANewerCodeWasGenerated() {
            EmailChangeConfirmDto dto = new EmailChangeConfirmDto(VERIFICATION_CODE, AUTH_CODE, RISK_SOURCE_EVENT_ID);
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            when(user.getEmail()).thenReturn(USER_EMAIL);
            when(emailChangeVerificationService.verifyCodeOrThrow(USER_ID, VERIFICATION_CODE))
                    .thenReturn(new EmailChangeCodeData(VERIFICATION_CODE, null, NEW_EMAIL));
            when(emailChangeVerificationService.getCurrentAttempts(USER_ID)).thenReturn(new AttemptsDto(0, 5, 5));
            when(userManagerService.getUserByIdForUpdateOrThrow(USER_ID)).thenReturn(user);
            when(accountSettingsManager.getAccountSettingsForUpdateByUserId(USER_ID)).thenReturn(settings);
            when(settings.getEmailChangeCode()).thenReturn(VERIFICATION_CODE + 1);

            assertThatThrownBy(() -> emailChangeService.confirmEmailChange(USER_ID, dto, request))
                    .isInstanceOf(VerificationCodeAlreadyUsedException.class);

            verify(emailChangeVerificationService, never()).removeCode(any());
            verify(emailUpdateService, never()).updateEmail(any(), any(), any());
        }
    }
}