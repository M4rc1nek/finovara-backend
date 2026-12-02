package com.finovara.authservice.settings.account.service.passwordpolicy.change;

import com.finovara.authservice.riskverification.service.RiskGuardService;
import com.finovara.authservice.settings.account.dto.passwordpolicy.ChangePasswordDto;
import com.finovara.authservice.settings.account.service.verification.CredentialValidationService;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChangePasswordWriter {

    private final UserManagerService userManagerService;
    private final CredentialValidationService credentialValidationService;
    private final PasswordUpdateService passwordUpdateService;
    private final RiskGuardService riskGuardService;

    @Transactional
    public void changePassword(Long userId, ChangePasswordDto changePasswordDto, HttpServletRequest request) {
        User user = userManagerService.getUserByIdForUpdateOrThrow(userId);
        String newPassword = changePasswordDto.newPassword();

        credentialValidationService.validateNewPassword(newPassword, changePasswordDto.confirmNewPassword(), user.getPassword());

        riskGuardService.guard(userId, RiskTriggerType.PASSWORD_CHANGED, user.getEmail(), changePasswordDto.riskVerificationSourceEventId(), request);

        passwordUpdateService.updatePassword(user, newPassword, request);
    }
}
