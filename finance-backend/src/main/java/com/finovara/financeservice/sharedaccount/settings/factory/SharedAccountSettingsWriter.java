package com.finovara.financeservice.sharedaccount.settings.factory;

import com.finovara.financeservice.sharedaccount.settings.SharedAccountSettings;
import com.finovara.financeservice.sharedaccount.settings.SharedAccountSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class SharedAccountSettingsWriter {

    private final SharedAccountSettingsRepository sharedAccountSettingsRepository;

    @Transactional
    public void createDefault(Long ownerId, Long memberId) {
        sharedAccountSettingsRepository.save(SharedAccountSettings.builder()
                .spendControlEnabled(false)
                .spendControlPercentage(BigDecimal.ZERO)
                .expenseAnalysisEnabled(false)
                .largeExpenseNotificationEnabled(false)
                .largeExpenseNotificationThreshold(BigDecimal.ZERO)
                .piggyBankGoalAchievedNotificationEnabled(false)
                .ownerId(ownerId)
                .memberId(memberId)
                .build());
    }
}
