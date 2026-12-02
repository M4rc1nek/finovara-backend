package com.finovara.authservice.settings.account.service.passwordpolicy;

import com.finovara.authservice.exception.badrequest.VerificationCodeAlreadyUsedException;
import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.service.passwordpolicy.attempts.PasswordResetVerificationService;
import com.finovara.authservice.settings.account.service.passwordpolicy.change.PasswordUpdateService;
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
public class PasswordResetWriter {

    private final UserManagerService userManagerService;
    private final AccountSettingsManager accountSettingsManager;
    private final PasswordResetVerificationService passwordResetVerificationService;
    private final PasswordUpdateService passwordUpdateService;

    @Transactional
    public void resetPassword(Long userId, Integer verifiedCode, String newPassword, HttpServletRequest request) {
        User user = userManagerService.getUserByIdForUpdateOrThrow(userId);
        AccountSettings settings = accountSettingsManager.getAccountSettingsForUpdateByUserId(userId);

        if (verifiedCode == null || !Objects.equals(settings.getResetPasswordCode(), verifiedCode)) {
            throw new VerificationCodeAlreadyUsedException("Verification code has already been used");
        }

        passwordResetVerificationService.removeCode(settings);
        passwordUpdateService.updatePassword(user, newPassword, request);
    }
}
