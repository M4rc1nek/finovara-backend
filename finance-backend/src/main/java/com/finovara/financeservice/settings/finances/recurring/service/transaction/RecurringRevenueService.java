package com.finovara.financeservice.settings.finances.recurring.service.transaction;

import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.util.model.RecurringType;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.settings.finances.recurring.dto.RecurringCommonFields;
import com.finovara.financeservice.settings.finances.recurring.dto.RecurringRevenueDto;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.service.support.RecurringSettingsSupport;
import com.finovara.financeservice.settings.finances.recurring.service.support.RecurringSettingsWriter;
import com.finovara.financeservice.settings.finances.recurring.service.validator.RecurringRevenueValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecurringRevenueService {

    private final RecurringSettingsSupport recurringSettingsSupport;
    private final RecurringSettingsWriter recurringSettingsWriter;
    private final RecurringRevenueValidator recurringRevenueValidator;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    public void saveRevenueSettings(Long userId, RecurringRevenueDto recurringRevenueDto) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(recurringRevenueDto.authorizationCode()));

        RecurringSettings settings = recurringSettingsSupport.getSettings(userId, RecurringType.REVENUE);
        settings.setRevenueCategory(recurringRevenueDto.revenueCategory());
        settings.setExpenseCategory(null);
        settings.setPiggyBankId(null);

        RecurringCommonFields fields = new RecurringCommonFields(recurringRevenueDto.enable(), recurringRevenueDto.amount(),
                recurringRevenueDto.periodType(), recurringRevenueDto.startDate(), recurringRevenueDto.endDate());
        recurringSettingsSupport.updateCommonFields(settings, fields);

        if (settings.isEnable()) {
            recurringRevenueValidator.validate(settings);
        }

        recurringSettingsWriter.save(settings, SettingType.REVENUE_RECURRING);
    }

    @Transactional(readOnly = true)
    public RecurringRevenueDto getRevenueSettings(Long userId) {
        RecurringSettings settings = recurringSettingsSupport.getSettings(userId, RecurringType.REVENUE);

        return new RecurringRevenueDto(
                settings.isEnable(),
                settings.getAmount(),
                settings.getRevenueCategory(),
                settings.getPeriodType(),
                settings.getStartDate(),
                settings.getEndDate(),
                settings.getNextExecutionDate(),
                null
        );
    }
}