package com.finovara.authservice.settings.account.service.emailpolicy.change;

import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.account.dto.emailpolicy.EmailChangeConfirmDto;
import com.finovara.authservice.settings.account.dto.emailpolicy.EmailChangeRequestDto;
import com.finovara.authservice.settings.account.dto.EmailChangeCodeData;
import com.finovara.authservice.settings.account.service.emailpolicy.attempts.EmailChangeVerificationService;
import com.finovara.authservice.riskverification.service.RiskGuardService;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.settings.account.service.verification.CredentialValidationService;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import com.finovara.authservice.util.confirmationpassword.service.PasswordValidator;
import com.finovara.authservice.util.email.EmailDomainValidator;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.authservice.settings.security.operationauthorization.service.AdditionalAuthorizationService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailChangeService {

    private final UserManagerService userManagerService;
    private final CredentialValidationService credentialValidationService;
    private final PasswordValidator passwordValidator;
    private final EmailDomainValidator emailDomainValidator;
    private final EmailChangeWriter emailChangeWriter;
    private final EmailChangeVerificationService emailChangeVerificationService;
    private final RiskGuardService riskGuardService;
    private final AdditionalAuthorizationService additionalAuthorizationService;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    public void requestEmailChange(Long userId, EmailChangeRequestDto dto) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(dto.authorizationCode()));

        User user = userManagerService.getUserByIdOrThrow(userId);

        validateEmailChangeRequest(user, dto);
        emailChangeWriter.requestEmailChange(userId, dto.email());
    }

    public AttemptsDto confirmEmailChange(Long userId, EmailChangeConfirmDto emailChangeConfirmDto, HttpServletRequest request) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(emailChangeConfirmDto.authorizationCode()));

        User user = userManagerService.getUserByIdOrThrow(userId);
        EmailChangeCodeData codeData = emailChangeVerificationService.verifyCodeOrThrow(userId, emailChangeConfirmDto.code());
        AttemptsDto attemptsDto = emailChangeVerificationService.getCurrentAttempts(userId);

        riskGuardService.guard(userId, RiskTriggerType.EMAIL_CHANGED, user.getEmail(), emailChangeConfirmDto.riskVerificationSourceEventId(), request);
        emailChangeWriter.confirmEmailChange(userId, codeData.pendingEmail(), codeData.code(), request);
        return attemptsDto;
    }

    private void validateEmailChangeRequest(User user, EmailChangeRequestDto dto) {
        credentialValidationService.validateEmailChange(user, dto.email());
        emailDomainValidator.validateDomainHasMxRecord(dto.email());
        passwordValidator.validatePassword(user.getId(), new ConfirmPasswordDto(dto.password()));
    }

}