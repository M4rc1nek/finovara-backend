package com.finovara.authservice.settings.account.service.passwordpolicy;

import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.account.dto.passwordpolicy.PasswordResetConfirmDto;
import com.finovara.authservice.settings.account.dto.passwordpolicy.PasswordResetRequestDto;
import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.service.passwordpolicy.attempts.PasswordResetVerificationService;
import com.finovara.authservice.settings.account.service.passwordpolicy.change.PasswordUpdateService;
import com.finovara.authservice.settings.account.service.passwordpolicy.change.PasswordUpdateWriter;
import com.finovara.authservice.settings.account.service.passwordpolicy.change.PreparedPasswordUpdate;
import com.finovara.authservice.settings.account.service.verification.CredentialValidationService;
import com.finovara.authservice.settings.account.service.verification.VerificationCodeEmailSender;
import com.finovara.authservice.exception.badrequest.VerificationCodeAlreadyUsedException;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.settings.account.AccountSettingsManager;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.authservice.util.attempts.dto.VerificationCodeData;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final String EMAIL = "user@test.com";
    private static final String STORED_EMAIL = "stored@test.com";
    private static final String NEW_PASSWORD = "newPassword1!";
    private static final String CONFIRM_NEW_PASSWORD = "newPassword1!";
    private static final String DIFFERENT_CONFIRM_PASSWORD = "otherPassword1!";
    private static final String CURRENT_PASSWORD_HASH = "hashedPassword";
    private static final int GENERATED_CODE = 111111;
    private static final int VERIFICATION_CODE = 222222;

    @Mock
    private CredentialValidationService credentialValidationService;

    @Mock
    private PasswordResetVerificationService passwordResetVerificationService;

    @Mock
    private VerificationCodeEmailSender verificationCodeEmailSender;

    @Mock
    private PasswordUpdateService passwordUpdateService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserManagerService userManagerService;

    @Mock
    private AccountSettingsManager accountSettingsManager;

    @Mock
    private HttpServletRequest request;

    @Mock
    private PasswordUpdateWriter passwordUpdateWriter;

    @InjectMocks
    private PasswordResetPersistenceWriter persistenceWriter;
    private PasswordResetService passwordResetService;
    private PasswordResetOperations passwordResetOperations;

    private User user;

    private AccountSettings settings;

    @BeforeEach
    void setUp() {
        user = mock(User.class);
        settings = mock(AccountSettings.class);
        passwordResetOperations = new PasswordResetOperations(passwordUpdateService, persistenceWriter);
        passwordResetService = new PasswordResetService(credentialValidationService, passwordResetVerificationService,
                verificationCodeEmailSender, passwordResetOperations, userRepository);
    }

    @Nested
    class RequestPasswordReset {

        private PasswordResetRequestDto dto;

        @BeforeEach
        void setUp() {
            dto = new PasswordResetRequestDto(EMAIL);
        }

        @Test
        void shouldGenerateAndSendCodeWhenUserExists() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getEmail()).thenReturn(EMAIL);
            when(passwordResetVerificationService.generateCode()).thenReturn(GENERATED_CODE);

            passwordResetService.requestPasswordReset(dto);

            verify(passwordResetVerificationService).generateCode();
            verify(verificationCodeEmailSender).sendPasswordResetCode(user, EMAIL, GENERATED_CODE);
        }

        @Test
        void shouldSendCodeToEmailStoredInUserWhenUserExists() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getEmail()).thenReturn(STORED_EMAIL);
            when(passwordResetVerificationService.generateCode()).thenReturn(GENERATED_CODE);

            passwordResetService.requestPasswordReset(dto);

            verify(verificationCodeEmailSender).sendPasswordResetCode(user, STORED_EMAIL, GENERATED_CODE);
        }

        @Test
        void shouldGenerateCodeBeforeSendingEmailWhenUserExists() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getEmail()).thenReturn(EMAIL);
            when(passwordResetVerificationService.generateCode()).thenReturn(GENERATED_CODE);

            passwordResetService.requestPasswordReset(dto);

            InOrder inOrder = inOrder(passwordResetVerificationService, verificationCodeEmailSender);
            inOrder.verify(passwordResetVerificationService).generateCode();
            inOrder.verify(verificationCodeEmailSender).sendPasswordResetCode(user, EMAIL, GENERATED_CODE);
        }

        @Test
        void shouldDoNothingWhenUserDoesNotExist() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.empty());

            passwordResetService.requestPasswordReset(dto);

            verifyNoInteractions(passwordResetVerificationService, verificationCodeEmailSender);
        }

        @Test
        void shouldThrowExceptionWhenDtoIsNull() {
            assertThatThrownBy(() -> passwordResetService.requestPasswordReset(null))
                    .isInstanceOf(NullPointerException.class);
            verifyNoInteractions(userRepository, passwordResetVerificationService, verificationCodeEmailSender);
        }

        @Test
        void shouldThrowExceptionWhenCodeGenerationFails() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(passwordResetVerificationService.generateCode()).thenThrow(new IllegalStateException("generation failed"));

            assertThatThrownBy(() -> passwordResetService.requestPasswordReset(dto))
                    .isInstanceOf(IllegalStateException.class);
            verifyNoInteractions(verificationCodeEmailSender);
        }

        @Test
        void shouldThrowExceptionWhenEmailSendingFails() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getEmail()).thenReturn(EMAIL);
            when(passwordResetVerificationService.generateCode()).thenReturn(GENERATED_CODE);
            doThrow(new IllegalStateException("send failed"))
                    .when(verificationCodeEmailSender)
                    .sendPasswordResetCode(user, EMAIL, GENERATED_CODE);

            assertThatThrownBy(() -> passwordResetService.requestPasswordReset(dto))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        void shouldThrowExceptionWhenUserLookupFails() {
            when(userRepository.findUserByEmail(EMAIL)).thenThrow(new IllegalStateException("db error"));

            assertThatThrownBy(() -> passwordResetService.requestPasswordReset(dto))
                    .isInstanceOf(IllegalStateException.class);
            verifyNoInteractions(passwordResetVerificationService, verificationCodeEmailSender);
        }
    }

    @Nested
    class ConfirmPasswordReset {

        private PasswordResetConfirmDto dto;

        private AttemptsDto attemptsDto;
        private PreparedPasswordUpdate preparedUpdate;

        @BeforeEach
        void setUp() {
            dto = new PasswordResetConfirmDto(EMAIL, NEW_PASSWORD, CONFIRM_NEW_PASSWORD, VERIFICATION_CODE);
            attemptsDto = new AttemptsDto(0, 5, 5);
            preparedUpdate = new PreparedPasswordUpdate(1L, "encoded-password", null);
        }

        private void stubSuccessfulPreparation() {
            when(user.getId()).thenReturn(1L);
            when(passwordUpdateService.prepare(1L, NEW_PASSWORD, request)).thenReturn(preparedUpdate);
        }

        private void stubTransactionalCodeCheck() {
            when(userManagerService.getUserByIdForUpdateOrThrow(1L)).thenReturn(user);
            when(accountSettingsManager.getAccountSettingsForUpdateByUserId(1L)).thenReturn(settings);
            when(settings.getResetPasswordCode()).thenReturn(VERIFICATION_CODE);
        }

        @Test
        void shouldUpdatePasswordWhenCodeAndPasswordAreValid() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            when(passwordResetVerificationService.getCurrentAttempts(EMAIL)).thenReturn(attemptsDto);
            stubSuccessfulPreparation();
            stubTransactionalCodeCheck();
            when(passwordResetVerificationService.verifyCodeOrThrow(EMAIL, VERIFICATION_CODE))
                    .thenReturn(new VerificationCodeData(VERIFICATION_CODE, null));

            AttemptsDto result = passwordResetService.confirmPasswordReset(dto, request);

            assertThat(result).isSameAs(attemptsDto);
            verify(credentialValidationService).validateNewPassword(NEW_PASSWORD, CONFIRM_NEW_PASSWORD, CURRENT_PASSWORD_HASH);
            verify(passwordResetVerificationService).verifyCodeOrThrow(EMAIL, VERIFICATION_CODE);
            verify(userManagerService).getUserByIdForUpdateOrThrow(1L);
            verify(accountSettingsManager).getAccountSettingsForUpdateByUserId(1L);
            verify(passwordResetVerificationService).removeCode(settings);
            verify(passwordUpdateService).prepare(1L, NEW_PASSWORD, request);
            verify(passwordUpdateWriter).update(preparedUpdate);
        }

        @Test
        void shouldReturnAttemptsReadBeforeCodeRemovalWhenResetSucceeds() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            when(passwordResetVerificationService.getCurrentAttempts(EMAIL)).thenReturn(attemptsDto);
            stubSuccessfulPreparation();
            stubTransactionalCodeCheck();
            when(passwordResetVerificationService.verifyCodeOrThrow(EMAIL, VERIFICATION_CODE))
                    .thenReturn(new VerificationCodeData(VERIFICATION_CODE, null));

            passwordResetService.confirmPasswordReset(dto, request);

            InOrder inOrder = inOrder(passwordResetVerificationService);
            inOrder.verify(passwordResetVerificationService).verifyCodeOrThrow(EMAIL, VERIFICATION_CODE);
            inOrder.verify(passwordResetVerificationService).getCurrentAttempts(EMAIL);
            inOrder.verify(passwordResetVerificationService).removeCode(settings);
        }

        @Test
        void shouldValidatePasswordBeforeVerifyingCodeAndUpdatingPasswordWhenDataIsValid() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            when(passwordResetVerificationService.getCurrentAttempts(EMAIL)).thenReturn(attemptsDto);
            stubSuccessfulPreparation();
            stubTransactionalCodeCheck();
            when(passwordResetVerificationService.verifyCodeOrThrow(EMAIL, VERIFICATION_CODE))
                    .thenReturn(new VerificationCodeData(VERIFICATION_CODE, null));

            passwordResetService.confirmPasswordReset(dto, request);

            InOrder inOrder = inOrder(credentialValidationService, passwordResetVerificationService, passwordUpdateService);
            inOrder.verify(credentialValidationService).validateNewPassword(NEW_PASSWORD, CONFIRM_NEW_PASSWORD, CURRENT_PASSWORD_HASH);
            inOrder.verify(passwordResetVerificationService).verifyCodeOrThrow(EMAIL, VERIFICATION_CODE);
            inOrder.verify(passwordUpdateService).prepare(1L, NEW_PASSWORD, request);
        }

        @Test
        void shouldThrowExceptionWhenUserDoesNotExist() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(dto, request))
                    .isInstanceOf(RequestedEntityNotFoundException.class);
            verifyNoInteractions(credentialValidationService, passwordResetVerificationService, passwordUpdateService);
        }

        @Test
        void shouldThrowExceptionWhenDtoIsNull() {
            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(null, request))
                    .isInstanceOf(NullPointerException.class);
            verifyNoInteractions(userRepository, credentialValidationService, passwordResetVerificationService, passwordUpdateService);
        }

        @Test
        void shouldThrowExceptionWhenNewPasswordValidationFails() {
            PasswordResetConfirmDto invalidDto = new PasswordResetConfirmDto(EMAIL, "short", "short", VERIFICATION_CODE);
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            doThrow(new IllegalArgumentException("password too short"))
                    .when(credentialValidationService)
                    .validateNewPassword("short", "short", CURRENT_PASSWORD_HASH);

            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(invalidDto, request))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(passwordResetVerificationService, never()).verifyCodeOrThrow(eq(EMAIL), eq(VERIFICATION_CODE));
            verify(passwordResetVerificationService, never()).removeCode(settings);
            verifyNoInteractions(passwordUpdateService);
        }

        @Test
        void shouldThrowExceptionWhenPasswordsDoNotMatch() {
            PasswordResetConfirmDto mismatchedDto = new PasswordResetConfirmDto(EMAIL, NEW_PASSWORD, DIFFERENT_CONFIRM_PASSWORD, VERIFICATION_CODE);
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            doThrow(new IllegalArgumentException("passwords do not match"))
                    .when(credentialValidationService)
                    .validateNewPassword(NEW_PASSWORD, DIFFERENT_CONFIRM_PASSWORD, CURRENT_PASSWORD_HASH);

            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(mismatchedDto, request))
                    .isInstanceOf(IllegalArgumentException.class);
            verifyNoInteractions(passwordResetVerificationService, passwordUpdateService);
        }

        @Test
        void shouldThrowExceptionWhenCodeVerificationFails() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            doThrow(new IllegalStateException("invalid code"))
                    .when(passwordResetVerificationService)
                    .verifyCodeOrThrow(EMAIL, VERIFICATION_CODE);

            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(dto, request))
                    .isInstanceOf(IllegalStateException.class);
            verify(passwordResetVerificationService, never()).getCurrentAttempts(EMAIL);
            verify(passwordResetVerificationService, never()).removeCode(settings);
            verifyNoInteractions(passwordUpdateService);
        }

        @Test
        void shouldThrowExceptionWhenCodeWasVerifiedBeforeANewerCodeWasGenerated() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            when(passwordResetVerificationService.getCurrentAttempts(EMAIL)).thenReturn(attemptsDto);
            stubSuccessfulPreparation();
            when(userManagerService.getUserByIdForUpdateOrThrow(1L)).thenReturn(user);
            when(accountSettingsManager.getAccountSettingsForUpdateByUserId(1L)).thenReturn(settings);
            when(settings.getResetPasswordCode()).thenReturn(VERIFICATION_CODE + 1);
            when(passwordResetVerificationService.verifyCodeOrThrow(EMAIL, VERIFICATION_CODE))
                    .thenReturn(new VerificationCodeData(VERIFICATION_CODE, null));

            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(dto, request))
                    .isInstanceOf(VerificationCodeAlreadyUsedException.class);

            verify(passwordResetVerificationService, never()).removeCode(settings);
            verify(passwordUpdateService).prepare(1L, NEW_PASSWORD, request);
        }

        @Test
        void shouldThrowExceptionWhenCodeIsNull() {
            PasswordResetConfirmDto nullCodeDto = new PasswordResetConfirmDto(EMAIL, NEW_PASSWORD, CONFIRM_NEW_PASSWORD, null);
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            doThrow(new IllegalStateException("invalid code"))
                    .when(passwordResetVerificationService)
                    .verifyCodeOrThrow(eq(EMAIL), isNull());

            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(nullCodeDto, request))
                    .isInstanceOf(IllegalStateException.class);
            verifyNoInteractions(passwordUpdateService);
        }

        @Test
        void shouldThrowExceptionWhenGettingCurrentAttemptsFails() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            when(passwordResetVerificationService.getCurrentAttempts(EMAIL)).thenThrow(new IllegalStateException("attempts error"));

            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(dto, request))
                    .isInstanceOf(IllegalStateException.class);
            verify(passwordResetVerificationService, never()).removeCode(settings);
            verifyNoInteractions(passwordUpdateService);
        }

        @Test
        void shouldThrowExceptionWhenCodeRemovalFails() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            when(passwordResetVerificationService.getCurrentAttempts(EMAIL)).thenReturn(attemptsDto);
            stubSuccessfulPreparation();
            stubTransactionalCodeCheck();
            when(passwordResetVerificationService.verifyCodeOrThrow(EMAIL, VERIFICATION_CODE))
                    .thenReturn(new VerificationCodeData(VERIFICATION_CODE, null));
            doThrow(new IllegalStateException("remove failed"))
                    .when(passwordResetVerificationService)
                    .removeCode(settings);

            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(dto, request))
                    .isInstanceOf(IllegalStateException.class);
            verify(passwordUpdateService).prepare(1L, NEW_PASSWORD, request);
        }

        @Test
        void shouldThrowExceptionWhenPasswordUpdateFails() {
            when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(user.getPassword()).thenReturn(CURRENT_PASSWORD_HASH);
            when(passwordResetVerificationService.getCurrentAttempts(EMAIL)).thenReturn(attemptsDto);
            stubSuccessfulPreparation();
            stubTransactionalCodeCheck();
            when(passwordResetVerificationService.verifyCodeOrThrow(EMAIL, VERIFICATION_CODE))
                    .thenReturn(new VerificationCodeData(VERIFICATION_CODE, null));
            doThrow(new IllegalStateException("update failed"))
                    .when(passwordUpdateWriter).update(preparedUpdate);

            assertThatThrownBy(() -> passwordResetService.confirmPasswordReset(dto, request))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}