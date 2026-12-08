package com.finovara.financeservice.settings.finances.expense.quantitylimit.service;

import com.finovara.contracts.exception.unprocessablecontent.MissingRequirementException;
import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.contracts.util.PeriodType;
import com.finovara.financeservice.expense.repository.ExpenseRepository;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.dto.CountQuantityLimitDto;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.validator.CountQuantityLimitValidator;
import com.finovara.financeservice.util.settings.SettingsManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CountQuantityLimitWriter {

    private final SettingsManager settingsManager;
    private final ExpenseRepository expenseRepository;
    private final CountQuantityLimitValidator countQuantityLimitValidator;
    private final OutboxService outboxService;

    @Transactional
    public void save(Long userId, CountQuantityLimitDto dto, boolean resetEmergencyModeUsed) {
        ExpenseSettings settings = settingsManager.getExpenseSettingsByUserId(userId);
        settings.setCountQuantityLimitEnabled(dto.expenseCountLimitEnabled());
        if (!dto.expenseCountLimitEnabled()) {
            settings.setQuantityLimitEmergencyModeUsed(false);
        } else {
            if (resetEmergencyModeUsed) {
                settings.setQuantityLimitEmergencyModeUsed(false);
            }
            settings.setNumberOfQuantityLimit(dto.numberOfQuantityLimit());
            settings.setPeriodType(dto.periodType());
        }

        SettingActivityStatus status = dto.expenseCountLimitEnabled() ? SettingActivityStatus.ENABLED : SettingActivityStatus.DISABLED;
        outboxService.save("User", userId.toString(), "settings.changed",
                new SettingsActivityEvent(userId, SettingType.EXPENSE_COUNT_LIMIT, status, LocalDateTime.now()));
    }

    @Transactional
    public void markEmergencyModeUsed(Long userId, CountQuantityLimitDto dto, PeriodType periodType,
                                      ConfirmPasswordDto confirmPasswordDto, boolean passwordVerified) {
        ExpenseSettings settings = settingsManager.getExpenseSettingsByUserId(userId);
        if (!settings.isCountQuantityLimitEnabled()) {
            return;
        }

        LocalDate today = LocalDate.now();
        long countedExpenses = expenseRepository.countExpensesByUserIdAndCreatedAtBetween(
                userId, periodType.getStartDate(today), today);
        if (countedExpenses + 1 <= dto.numberOfQuantityLimit()) {
            return;
        }

        countQuantityLimitValidator.validateEmergencyMode(countedExpenses, confirmPasswordDto, settings);
        if (!passwordVerified) {
            throw new MissingRequirementException("Quantity limit exceeded, please retry");
        }
        settings.setQuantityLimitEmergencyModeEnabled(false);
        settings.setQuantityLimitEmergencyModeUsed(true);
    }
}
