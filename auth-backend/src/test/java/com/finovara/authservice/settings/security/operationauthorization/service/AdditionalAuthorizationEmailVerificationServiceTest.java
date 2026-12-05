package com.finovara.authservice.settings.security.operationauthorization.service;

import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.account.service.verification.VerificationCodeEmailSender;
import com.finovara.authservice.exception.badrequest.VerificationCodeAlreadyUsedException;
import com.finovara.authservice.util.attempts.properties.VerificationCodeProperties;
import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeRequest;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeResponse;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeData;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.attempts.VerificationCodeAttemptsTemplate;
import com.finovara.authservice.util.attempts.VerificationCodeVerifier;
import com.finovara.authservice.util.authorization.generator.SecretGenerator;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.outbox.OutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdditionalAuthorizationEmailVerificationServiceTest {

    private static final Long USER_ID = 1L;
    private static final int GENERATED_CODE = 123456;
    private static final String IP_ADDRESS = "127.0.0.1";
    private static final String BROWSER = "Chrome";
    private static final String LOCATION = "Localhost";

    @Mock
    private VerificationCodeEmailSender verificationCodeEmailSender;

    @Mock
    private SecretGenerator secretGenerator;

    @Mock
    private VerificationCodeVerifier verificationCodeVerifier;

    @Mock
    private VerificationCodeAttemptsTemplate attemptsTemplate;

    @Mock
    private SecuritySettingsRepository securitySettingsRepository;

    @Mock
    private VerificationCodeProperties properties;

    @Mock
    private UserManagerService userManagerService;

    @Mock
    private SecuritySettingsManager securitySettingsManager;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private AdditionalAuthorizationEmailVerificationWriter writer;

    @InjectMocks
    private AdditionalAuthorizationEmailCodeWriter codeWriter;

    private MockHttpServletRequest httpServletRequest;

    private AdditionalAuthorizationEmailVerificationService service;

    private SecuritySettings securitySettings;
    private User user;

    @BeforeEach
    void setUp() {
        service = new AdditionalAuthorizationEmailVerificationService(verificationCodeEmailSender, secretGenerator,
                passwordEncoder, verificationCodeVerifier, attemptsTemplate, securitySettingsRepository, properties,
                userManagerService, securitySettingsManager, writer, codeWriter);
        user = mock(User.class);
        securitySettings = mock(SecuritySettings.class);
        httpServletRequest = new MockHttpServletRequest();
        httpServletRequest.setRemoteAddr(IP_ADDRESS);
        httpServletRequest.addHeader("User-Agent", BROWSER + "/120.0");
    }

    @Nested
    class ConfirmAdditionalAuthorizationCode {

        @Test
        void shouldReturnAttemptsAndGeneratedAuthorizationCodeWhenVerificationSucceeds() {
            when(userManagerService.getUserByIdForUpdateOrThrow(USER_ID)).thenReturn(user);
            when(securitySettingsManager.getSecuritySettingsForUpdateOrThrow(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.getAdditionalAuthorizationEmailCode()).thenReturn(GENERATED_CODE);
            AdditionalAuthorizationEmailCodeRequest dto = new AdditionalAuthorizationEmailCodeRequest(GENERATED_CODE);
            when(securitySettingsRepository.findAdditionalAuthorizationEmailCodeByUserId(USER_ID))
                    .thenReturn(Optional.of(new AdditionalAuthorizationEmailCodeData(GENERATED_CODE, LocalDateTime.now().plusMinutes(5))));
            when(properties.getMaxAttempts()).thenReturn(5);
            when(properties.getAttemptsExpirationMinutes()).thenReturn(2);
            when(securitySettingsRepository.getAdditionalAuthorizationAttemptsByUserId(USER_ID)).thenReturn(1);
            when(attemptsTemplate.getCurrent(any(), eq(1))).thenReturn(new AttemptsDto(1, 5, 4));

            AdditionalAuthorizationEmailCodeResponse result = service.enableAdditionalAuthorizationByEmailCode(USER_ID, dto, httpServletRequest);

            assertEquals(1, result.attempts().used());
            assertEquals(5, result.attempts().max());
            assertEquals(4, result.attempts().remaining());
            verify(securitySettings).setAdditionalAuthorizationEmailCode(null);
            verify(securitySettings).setAdditionalAuthorizationEmailCodeExpiresAt(null);
            verify(securitySettings).setAdditionalAuthorizationAttempts(0);
            verify(securitySettings).setAdditionalAuthorizationEnabled(true);
            verify(securitySettings).setAdditionalAuthorizationCode(passwordEncoder.encode("123456"));
            verify(securitySettingsRepository, times(1)).save(securitySettings);
            verify(secretGenerator).generateAdditionalAuthorizationCode();
        }

        @Test
        void shouldPublishEnabledEventWhenVerificationSucceeds() {
            when(userManagerService.getUserByIdForUpdateOrThrow(USER_ID)).thenReturn(user);
            when(securitySettingsManager.getSecuritySettingsForUpdateOrThrow(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.getAdditionalAuthorizationEmailCode()).thenReturn(GENERATED_CODE);
            AdditionalAuthorizationEmailCodeRequest dto = new AdditionalAuthorizationEmailCodeRequest(GENERATED_CODE);
            when(securitySettingsRepository.findAdditionalAuthorizationEmailCodeByUserId(USER_ID))
                    .thenReturn(Optional.of(new AdditionalAuthorizationEmailCodeData(GENERATED_CODE, LocalDateTime.now().plusMinutes(5))));
            when(properties.getMaxAttempts()).thenReturn(5);
            when(properties.getAttemptsExpirationMinutes()).thenReturn(2);
            when(securitySettingsRepository.getAdditionalAuthorizationAttemptsByUserId(USER_ID)).thenReturn(1);
            when(attemptsTemplate.getCurrent(any(), eq(1))).thenReturn(new AttemptsDto(1, 5, 4));

            service.enableAdditionalAuthorizationByEmailCode(USER_ID, dto, httpServletRequest);

            ArgumentCaptor<AccountChangeActivityEvent> eventCaptor = ArgumentCaptor.forClass(AccountChangeActivityEvent.class);
            verify(outboxService, times(1)).save(eq("User"), eq(USER_ID.toString()), eq("account.changed"), eventCaptor.capture());

            AccountChangeActivityEvent publishedEvent = eventCaptor.getValue();
            assertEquals(AccountChangeActivityType.ADDITIONAL_AUTHORIZATION_ENABLED, publishedEvent.type());
            assertEquals(USER_ID, publishedEvent.userId());
            assertEquals(IP_ADDRESS, publishedEvent.ipAddress());
            assertEquals(BROWSER, publishedEvent.browser());
            assertEquals(LOCATION, publishedEvent.location());
        }

        @Test
        void shouldThrowExceptionWhenVerificationFails() {
            AdditionalAuthorizationEmailCodeRequest dto = new AdditionalAuthorizationEmailCodeRequest(GENERATED_CODE);
            when(properties.getMaxAttempts()).thenReturn(5);
            when(properties.getAttemptsExpirationMinutes()).thenReturn(2);
            when(securitySettingsRepository.findAdditionalAuthorizationEmailCodeByUserId(USER_ID))
                    .thenReturn(Optional.of(new AdditionalAuthorizationEmailCodeData(GENERATED_CODE, LocalDateTime.now().plusMinutes(5))));
            doThrow(new RuntimeException("attempts exceeded"))
                    .when(verificationCodeVerifier)
                    .verifyAttemptsOrThrow(any(), any(), eq(GENERATED_CODE), any(), any());

            assertThrows(RuntimeException.class,
                    () -> service.enableAdditionalAuthorizationByEmailCode(USER_ID, dto, httpServletRequest));

            verify(securitySettingsRepository, times(0)).save(any());
            verifyNoInteractions(outboxService);
        }

        @Test
        void shouldThrowExceptionWhenCodeWasVerifiedBeforeANewerCodeWasGenerated() {
            AdditionalAuthorizationEmailCodeRequest dto = new AdditionalAuthorizationEmailCodeRequest(GENERATED_CODE);
            when(properties.getMaxAttempts()).thenReturn(5);
            when(properties.getAttemptsExpirationMinutes()).thenReturn(2);
            when(securitySettingsRepository.findAdditionalAuthorizationEmailCodeByUserId(USER_ID))
                    .thenReturn(Optional.of(new AdditionalAuthorizationEmailCodeData(GENERATED_CODE, LocalDateTime.now().plusMinutes(5))));
            when(userManagerService.getUserByIdForUpdateOrThrow(USER_ID)).thenReturn(user);
            when(securitySettingsManager.getSecuritySettingsForUpdateOrThrow(USER_ID)).thenReturn(securitySettings);
            when(securitySettings.getAdditionalAuthorizationEmailCode()).thenReturn(GENERATED_CODE + 1);

            assertThrows(VerificationCodeAlreadyUsedException.class,
                    () -> service.enableAdditionalAuthorizationByEmailCode(USER_ID, dto, httpServletRequest));

            verify(securitySettingsRepository, times(0)).save(securitySettings);
            verifyNoInteractions(outboxService);
        }
    }
}
