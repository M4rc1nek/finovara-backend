package com.finovara.financeservice.util.settings.recurring;

import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class RecurringSettingsManager {
    private final RecurringSettingsRepository recurringSettingsRepository;

    public Optional<RecurringSettings> findByUserIdAndPiggyBankIdForUpdate(Long userId, Long piggyBankId) {
        return recurringSettingsRepository.findByUserIdAndPiggyBankIdForUpdate(userId, piggyBankId);
    }

    public List<RecurringSettings> getAllByPiggyBankIds(List<Long> piggyBankIds) {
        return recurringSettingsRepository.findAllByPiggyBankIdIn(piggyBankIds);
    }

}
