package com.finovara.financeservice.piggybank.goalplanner.service;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.piggybank.goalplanner.dto.GoalPlannerCompletionSummaryDto;
import com.finovara.financeservice.piggybank.goalplanner.dto.GoalPlannerDto;
import com.finovara.financeservice.piggybank.goalplanner.dto.GoalPlannerSummaryDto;
import com.finovara.financeservice.piggybank.goalplanner.mapper.GoalPlannerMapper;
import com.finovara.financeservice.piggybank.goalplanner.model.GoalPlanner;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GoalPlannerService {

    private final PiggyBankManagerService piggyBankManagerService;
    private final GoalPlannerMapper goalPlannerMapper;
    private final GoalPlannerWriter goalPlannerWriter;

    public Long createGoalPlanner(Long userId, GoalPlannerDto goalPlannerDto) {
        return goalPlannerWriter.createGoalPlanner(userId, goalPlannerDto);
    }

    @Transactional(readOnly = true)
    public GoalPlannerDto getGoalPlanner(Long userId, Long piggyBankId) {
        PiggyBank piggyBank = findPiggyBankWithPlanner(userId, piggyBankId);
        return goalPlannerMapper.toDto(piggyBank.getGoalPlanner(), piggyBank);
    }

    @Transactional(readOnly = true)
    public GoalPlannerSummaryDto getGoalPlannerSummary(Long userId, Long piggyBankId) {
        PiggyBank piggyBank = findPiggyBankWithPlanner(userId, piggyBankId);
        return goalPlannerMapper.toSummaryDto(piggyBank.getGoalPlanner(), piggyBank);
    }

    @Transactional(readOnly = true)
    public GoalPlannerCompletionSummaryDto getGoalCompletionSummary(Long userId, Long piggyBankId) {
        PiggyBank piggyBank = findPiggyBankWithPlanner(userId, piggyBankId);
        GoalPlanner goalPlanner = piggyBank.getGoalPlanner();

        if (goalPlanner.getCompletedAt() == null) {
            throw new RequestedEntityNotFoundException("Goal not yet completed");
        }

        return goalPlannerMapper.toCompletionDto(goalPlanner, piggyBank);
    }

    private PiggyBank findPiggyBankWithPlanner(Long userId, Long piggyBankId) {
        PiggyBank piggyBank = piggyBankManagerService.findPiggyBankByUserId(piggyBankId, userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Piggy bank not found"));

        if (piggyBank.getGoalPlanner() == null) {
            throw new RequestedEntityNotFoundException("Goal planner not found");
        }
        return piggyBank;
    }
}