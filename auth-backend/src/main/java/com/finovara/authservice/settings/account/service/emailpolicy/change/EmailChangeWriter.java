package com.finovara.authservice.settings.account.service.emailpolicy.change;

import com.finovara.authservice.exception.badrequest.VerificationCodeAlreadyUsedException;
import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.service.emailpolicy.attempts.EmailChangeVerificationService;
import com.finovara.authservice.settings.account.service.verification.VerificationCodeEmailSender;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.settings.account.AccountSettingsManager;
import com.finovara.authservice.util.user.service.UserManagerService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class EmailChangeWriter {

    private final EmailChangeVerificationService emailChangeVerificationService;
    private final VerificationCodeEmailSender verificationCodeEmailSender;
    private final AccountSettingsManager accountSettingsManager;
    private final UserManagerService userManagerService;
    private final EmailUpdateService emailUpdateService;

    @Transactional
    public void requestEmailChange(Long userId, String newEmail) {
        User user = userManagerService.getUserByIdOrThrow(userId);
        int code = emailChangeVerificationService.generateCode(user.getAccountSettings(), newEmail);
        verificationCodeEmailSender.sendEmailChangeCode(user, newEmail, code);
    }

    @Transactional
    public void confirmEmailChange(Long userId, String newEmail, Integer verifiedCode, HttpServletRequest request) {
        User user = userManagerService.getUserByIdForUpdateOrThrow(userId);
        AccountSettings settings = accountSettingsManager.getAccountSettingsForUpdateByUserId(userId);

        if (newEmail == null || verifiedCode == null || !Objects.equals(settings.getEmailChangeCode(), verifiedCode)
                || !newEmail.equals(settings.getPendingEmail())) {
            throw new VerificationCodeAlreadyUsedException("Verification code has already been used");
        }

        emailChangeVerificationService.removeCode(settings);
        emailUpdateService.updateEmail(user, newEmail, request);
    }
}
