package com.finovara.financeservice.settings.piggybank.completion.service;

import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.settings.piggybank.completion.dto.GoalCompletionDto;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GoalCompletionWriter {

    private final PiggyBankManagerService piggyBankManagerService;

    @Transactional
    public void setStrategy(Long userId, Long piggyBankId, GoalCompletionDto dto) {
        PiggyBank piggyBank = piggyBankManagerService.getPiggyBankForUpdateOrThrow(piggyBankId, userId);
        PiggyBankSettings settings = piggyBank.getSettings();
        settings.setGoalCompletionStrategy(dto.strategy());
    }
}
