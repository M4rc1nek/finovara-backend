package com.finovara.authservice.settings.account.service.passwordpolicy;

import com.finovara.authservice.settings.account.service.passwordpolicy.change.PasswordUpdateService;
import com.finovara.authservice.settings.account.service.passwordpolicy.change.PreparedPasswordUpdate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PasswordResetOperations {

    private final PasswordUpdateService passwordUpdateService;
    private final PasswordResetPersistenceWriter persistenceWriter;

    public void resetPassword(Long userId, Integer verifiedCode, String newPassword, HttpServletRequest request) {
        PreparedPasswordUpdate update = passwordUpdateService.prepare(userId, newPassword, request);
        persistenceWriter.resetPassword(userId, verifiedCode, update);
    }
}
