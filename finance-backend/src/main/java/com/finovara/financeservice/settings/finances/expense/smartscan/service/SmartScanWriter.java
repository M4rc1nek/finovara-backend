package com.finovara.financeservice.settings.finances.expense.smartscan.service;

import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;
import com.finovara.financeservice.util.settings.SettingsManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SmartScanWriter {

    private final SettingsManager settingsManager;
    private final OutboxService outboxService;

    @Transactional
    public void save(Long userId, boolean enabled) {
        ExpenseSettings settings = settingsManager.getExpenseSettingsByUserId(userId);
        settings.setSmartScanEnabled(enabled);

        SettingActivityStatus status = enabled ? SettingActivityStatus.ENABLED : SettingActivityStatus.DISABLED;
        outboxService.save("User", userId.toString(), "settings.changed",
                new SettingsActivityEvent(userId, SettingType.EXPENSE_SMART_SCAN, status, LocalDateTime.now()));
    }
}
