package com.finovara.authservice.settings.security.operationauthorization.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdditionalAuthorizationWriter {

    private final SecuritySettingsManager securitySettingsManager;
    private final SecuritySettingsRepository securitySettingsRepository;
    private final OutboxService outboxService;

    @Transactional
    public void disable(Long userId, AccountChangeActivityEvent activity) {
        SecuritySettings settings = securitySettingsManager.getSecuritySettingsForUpdateOrThrow(userId);
        settings.setAdditionalAuthorizationEnabled(false);
        settings.setAdditionalAuthorizationCode(null);
        securitySettingsRepository.save(settings);
        outboxService.save("User", userId.toString(), "account.changed", activity);
    }

    @Transactional
    public void setVisible(Long userId, boolean visible) {
        SecuritySettings settings = securitySettingsManager.getSecuritySettingsForUpdateOrThrow(userId);
        if (settings.isAdditionalAuthorizationEnabled()) {
            settings.setAdditionalAuthorizationVisible(visible);
            securitySettingsRepository.save(settings);
        }
    }
}
