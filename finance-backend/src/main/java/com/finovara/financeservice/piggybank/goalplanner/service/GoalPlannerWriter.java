package com.finovara.financeservice.piggybank.goalplanner.service;

import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.piggybank.goalplanner.dto.GoalPlannerDto;
import com.finovara.financeservice.piggybank.goalplanner.model.GoalPlanner;
import com.finovara.financeservice.piggybank.goalplanner.repository.GoalPlannerRepository;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class GoalPlannerWriter {

    private final GoalPlannerRepository goalPlannerRepository;
    private final PiggyBankRepository piggyBankRepository;

    @Transactional
    public Long createGoalPlanner(Long userId, GoalPlannerDto goalPlannerDto) {
        PiggyBank piggyBank = piggyBankRepository
                .findByIdAndUserIdForUpdate(goalPlannerDto.piggyBankId(), userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Piggy bank not found"));

        if (piggyBank.getGoalPlanner() != null) {
            throw new EntityAlreadyExistsException("Goal planner already exists for this piggy bank");
        }

        GoalPlanner goalPlanner = goalPlannerRepository.save(GoalPlanner.builder()
                .topic(goalPlannerDto.topic())
                .targetDate(goalPlannerDto.targetDate())
                .createdAt(LocalDateTime.now())
                .userId(userId)
                .build());

        piggyBank.setGoalPlanner(goalPlanner);
        updateCompletionStatus(piggyBank);
        return goalPlanner.getId();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void checkAndMarkGoalCompletion(PiggyBank piggyBank) {
        updateCompletionStatus(piggyBank);
    }

    private void updateCompletionStatus(PiggyBank piggyBank) {
        GoalPlanner goalPlanner = piggyBank.getGoalPlanner();
        if (goalPlanner == null) {
            return;
        }

        BigDecimal goalAmount = piggyBank.getGoalAmount();
        boolean goalReached = goalAmount != null && piggyBank.getAmount().compareTo(goalAmount) >= 0;

        if (goalReached && goalPlanner.getCompletedAt() == null) {
            goalPlanner.setCompletedAt(LocalDateTime.now());
        } else if (!goalReached && goalPlanner.getCompletedAt() != null) {
            goalPlanner.setCompletedAt(null);
        }
    }
}
