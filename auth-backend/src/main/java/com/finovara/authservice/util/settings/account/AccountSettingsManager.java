package com.finovara.authservice.util.settings.account;

import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.repository.AccountSettingsRepository;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccountSettingsManager {

    private final AccountSettingsRepository accountSettingsRepository;

    public AccountSettings getAccountSettingsForUpdateByUserId(Long userId) {
        return accountSettingsRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Account settings not found"));
    }

    public AccountSettings getAccountSettingsForUpdateByEmail(String email) {
        return accountSettingsRepository.findByUserEmailForUpdate(email)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Account settings not found"));
    }
}
