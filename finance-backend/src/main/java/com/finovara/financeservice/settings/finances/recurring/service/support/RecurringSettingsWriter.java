package com.finovara.financeservice.settings.finances.recurring.service.support;

import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.financeservice.settings.finances.recurring.dto.RecurringCommonFields;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecurringSettingsWriter {

    private final RecurringSettingsSupport recurringSettingsSupport;
    private final RecurringSettingsRepository recurringSettingsRepository;

    @Transactional
    public void save(RecurringSettings candidate, SettingType settingType) {
        RecurringSettings settings = recurringSettingsSupport.getSettingsForUpdate(candidate.getUserId(), candidate.getType());
        settings.setRevenueCategory(candidate.getRevenueCategory());
        settings.setExpenseCategory(candidate.getExpenseCategory());
        settings.setPiggyBankId(candidate.getPiggyBankId());

        recurringSettingsSupport.applyCommonFields(candidate.getUserId(), settings,
                new RecurringCommonFields(candidate.isEnable(), candidate.getAmount(), candidate.getPeriodType(),
                        candidate.getStartDate(), candidate.getEndDate()), settingType);
        recurringSettingsRepository.save(settings);
    }
}
