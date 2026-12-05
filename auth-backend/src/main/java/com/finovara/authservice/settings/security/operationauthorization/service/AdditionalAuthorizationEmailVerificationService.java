package com.finovara.authservice.settings.security.operationauthorization.service;

import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.account.service.verification.VerificationCodeEmailSender;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeData;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeRequest;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeResponse;
import com.finovara.authservice.settings.security.operationauthorization.service.attempts.AdditionalAuthorizationAttemptsHandler;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.attempts.VerificationCodeAttemptsTemplate;
import com.finovara.authservice.util.attempts.VerificationCodeVerifier;
import com.finovara.authservice.util.attempts.dto.AttemptsContext;
import com.finovara.authservice.util.attempts.properties.VerificationCodeProperties;
import com.finovara.authservice.util.authorization.generator.SecretGenerator;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;

import static com.finovara.contracts.user.clientdata.browser.UserBrowser.getBrowser;
import static com.finovara.contracts.user.clientdata.ip.ClientIp.getClientIpAddress;
import static com.finovara.contracts.user.clientdata.location.UserLocation.getLocationFromIp;

@Service
@RequiredArgsConstructor
public class AdditionalAuthorizationEmailVerificationService {

    private static final String ATTEMPTS_EXCEEDED_MESSAGE = "Additional authorization code attempts limit exceeded";

    private final VerificationCodeEmailSender verificationCodeEmailSender;
    private final SecretGenerator secretGenerator;
    private final PasswordEncoder passwordEncoder;
    private final VerificationCodeVerifier verificationCodeVerifier;
    private final VerificationCodeAttemptsTemplate attemptsTemplate;
    private final SecuritySettingsRepository securitySettingsRepository;
    private final VerificationCodeProperties properties;
    private final UserManagerService userManagerService;
    private final SecuritySettingsManager securitySettingsManager;
    private final AdditionalAuthorizationEmailVerificationWriter writer;
    private final AdditionalAuthorizationEmailCodeWriter emailCodeWriter;

    public void requestAdditionalAuthorizationEmail(Long userId) {
        User user = userManagerService.getUserByIdOrThrow(userId);
        int code = secretGenerator.generateSecureCode();
        verificationCodeEmailSender.sendAuthorizationConfirmCode(user, user.getEmail(), code);
        emailCodeWriter.saveCode(userId, code, LocalDateTime.now().plusMinutes(properties.getCodeExpirationMinutes()));
    }

    public AdditionalAuthorizationEmailCodeResponse enableAdditionalAuthorizationByEmailCode(Long userId, AdditionalAuthorizationEmailCodeRequest dto, HttpServletRequest httpServletRequest) {
        AttemptsContext context = new AttemptsContext(properties.getMaxAttempts(), properties.getAttemptsExpirationMinutes(), ATTEMPTS_EXCEEDED_MESSAGE);
        AdditionalAuthorizationEmailCodeData codeData = securitySettingsRepository.findAdditionalAuthorizationEmailCodeByUserId(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Security settings not found"));

        verificationCodeVerifier.verifyAttemptsOrThrow(codeData.code(), codeData.expiresAt(), dto.code(), context, new AdditionalAuthorizationAttemptsHandler(userId, securitySettingsManager));

        AttemptsDto attemptsDto = attemptsTemplate.getCurrent(context, securitySettingsRepository.getAdditionalAuthorizationAttemptsByUserId(userId));

        String generatedCode = secretGenerator.generateAdditionalAuthorizationCode();
        String encodedCode = passwordEncoder.encode(generatedCode);
        String ipAddress = getClientIpAddress(httpServletRequest);
        AccountChangeActivityEvent activity = new AccountChangeActivityEvent(userId,
                AccountChangeActivityType.ADDITIONAL_AUTHORIZATION_ENABLED, getBrowser(httpServletRequest),
                ipAddress, getLocationFromIp(ipAddress), LocalDateTime.now());
        return writer.enableAdditionalAuthorization(userId, codeData.code(), attemptsDto, generatedCode, encodedCode, activity);
    }
}
