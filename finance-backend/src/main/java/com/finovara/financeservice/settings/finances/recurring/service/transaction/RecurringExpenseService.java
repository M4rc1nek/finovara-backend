package com.finovara.financeservice.settings.finances.recurring.service.transaction;

import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.util.model.RecurringType;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.limit.model.Limit;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;
import com.finovara.financeservice.settings.finances.recurring.dto.RecurringCommonFields;
import com.finovara.financeservice.settings.finances.recurring.dto.RecurringExpenseDto;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.service.support.RecurringSettingsSupport;
import com.finovara.financeservice.settings.finances.recurring.service.support.RecurringSettingsWriter;
import com.finovara.financeservice.settings.finances.recurring.service.validator.ExpenseSettingsValidator;
import com.finovara.financeservice.util.limit.manager.LimitManagerService;
import com.finovara.financeservice.util.settings.SettingsManager;
import com.finovara.financeservice.util.wallet.WalletManagerService;
import com.finovara.financeservice.wallet.model.Wallet;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RecurringExpenseService {

    private final RecurringSettingsSupport recurringSettingsSupport;
    private final RecurringSettingsWriter recurringSettingsWriter;
    private final ExpenseSettingsValidator expenseSettingsValidator;
    private final SettingsManager settingsManager;
    private final WalletManagerService walletManagerService;
    private final LimitManagerService limitManagerService;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    public void saveExpenseSettings(Long userId, RecurringExpenseDto recurringExpenseDto) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(recurringExpenseDto.authorizationCode()));

        RecurringSettings settings = recurringSettingsSupport.getSettings(userId, RecurringType.EXPENSE);
        settings.setExpenseCategory(recurringExpenseDto.expenseCategory());
        settings.setRevenueCategory(null);
        settings.setPiggyBankId(null);

        RecurringCommonFields fields = new RecurringCommonFields(recurringExpenseDto.enable(), recurringExpenseDto.amount(),
                recurringExpenseDto.periodType(), recurringExpenseDto.startDate(), recurringExpenseDto.endDate());
        recurringSettingsSupport.updateCommonFields(settings, fields);

        if (settings.isEnable()) {
            ExpenseSettings expenseSettings = settingsManager.getExpenseSettingsByUserId(userId);
            Wallet wallet = walletManagerService.getWalletByUserIdOrThrow(userId);
            List<Limit> limits = limitManagerService.getActiveLimitsByUserId(userId);

            expenseSettingsValidator.validate(settings, expenseSettings, wallet, limits);
        }

        recurringSettingsWriter.save(settings, SettingType.EXPENSE_RECURRING);
    }

    @Transactional(readOnly = true)
    public RecurringExpenseDto getExpenseSettings(Long userId) {
        RecurringSettings settings = recurringSettingsSupport.getSettings(userId, RecurringType.EXPENSE);

        return new RecurringExpenseDto(
                settings.isEnable(),
                settings.getAmount(),
                settings.getExpenseCategory(),
                settings.getPeriodType(),
                settings.getStartDate(),
                settings.getEndDate(),
                settings.getNextExecutionDate(),
                null
        );
    }
}