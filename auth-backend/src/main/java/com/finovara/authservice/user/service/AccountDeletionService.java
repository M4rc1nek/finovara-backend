package com.finovara.authservice.user.service;

import com.finovara.authservice.util.confirmationpassword.service.PasswordValidator;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    private final PasswordValidator passwordValidator;
    private final AccountDeletionWriter accountDeletionWriter;

    public void deleteAccount(ConfirmPasswordDto confirmPasswordDto, Long userId) {
        passwordValidator.validatePassword(userId, confirmPasswordDto);

        try {
            accountDeletionWriter.deleteAccount(userId);
        } catch (ObjectOptimisticLockingFailureException ex) {
            log.warn("Concurrent modification detected while removing shared account for userId={}. " +
                    "The other party likely deleted/left the shared account at the same time.", userId);
            throw ex;
        }
        log.info("User account has been deleted. userId={}", userId);
    }
}
