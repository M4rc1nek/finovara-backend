package com.finovara.financeservice.piggybank.goalplanner.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.piggybank.goalplanner.dto.GoalPlannerDto;
import com.finovara.financeservice.piggybank.goalplanner.model.GoalPlanner;
import com.finovara.financeservice.piggybank.goalplanner.repository.GoalPlannerRepository;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GoalPlannerWriterTest {

    private static final Long USER_ID = 1L;
    private static final Long PIGGY_BANK_ID = 10L;
    private static final Long GOAL_PLANNER_ID = 7L;
    private static final BigDecimal GOAL_AMOUNT = new BigDecimal("1000.00");

    @Mock
    private GoalPlannerRepository goalPlannerRepository;

    @Mock
    private PiggyBankRepository piggyBankRepository;

    @InjectMocks
    private GoalPlannerWriter writer;

    private PiggyBank piggyBank;
    private GoalPlannerDto goalPlannerDto;

    @BeforeEach
    void setUp() {
        piggyBank = PiggyBank.builder()
                .id(PIGGY_BANK_ID)
                .userId(USER_ID)
                .amount(new BigDecimal("500.00"))
                .goalAmount(GOAL_AMOUNT)
                .build();
        goalPlannerDto = new GoalPlannerDto(null, PIGGY_BANK_ID, "Holiday", null,
                LocalDate.of(2027, 1, 1), null);
    }

    @Nested
    class CreateGoalPlanner {

        @Test
        void shouldSavePlannerAndAssignItToPiggyBankWhenNoPlannerExists() {
            GoalPlanner savedPlanner = GoalPlanner.builder().id(GOAL_PLANNER_ID).build();
            when(piggyBankRepository.findByIdAndUserIdForUpdate(PIGGY_BANK_ID, USER_ID))
                    .thenReturn(Optional.of(piggyBank));
            when(goalPlannerRepository.save(any(GoalPlanner.class))).thenReturn(savedPlanner);

            Long result = writer.createGoalPlanner(USER_ID, goalPlannerDto);

            assertEquals(GOAL_PLANNER_ID, result);
            assertSame(savedPlanner, piggyBank.getGoalPlanner());
            assertNull(savedPlanner.getCompletedAt());
            ArgumentCaptor<GoalPlanner> plannerCaptor = ArgumentCaptor.forClass(GoalPlanner.class);
            verify(goalPlannerRepository).save(plannerCaptor.capture());
            assertEquals(USER_ID, plannerCaptor.getValue().getUserId());
            assertEquals("Holiday", plannerCaptor.getValue().getTopic());
            assertNotNull(plannerCaptor.getValue().getCreatedAt());
        }

        @Test
        void shouldMarkPlannerCompletedWhenPiggyBankAlreadyReachedGoal() {
            piggyBank.setAmount(GOAL_AMOUNT);
            GoalPlanner savedPlanner = GoalPlanner.builder().id(GOAL_PLANNER_ID).build();
            when(piggyBankRepository.findByIdAndUserIdForUpdate(PIGGY_BANK_ID, USER_ID))
                    .thenReturn(Optional.of(piggyBank));
            when(goalPlannerRepository.save(any(GoalPlanner.class))).thenReturn(savedPlanner);

            writer.createGoalPlanner(USER_ID, goalPlannerDto);

            assertNotNull(savedPlanner.getCompletedAt());
        }

        @Test
        void shouldNotMarkPlannerCompletedWhenPiggyBankGoalAmountIsNull() {
            piggyBank.setGoalAmount(null);
            GoalPlanner savedPlanner = GoalPlanner.builder().id(GOAL_PLANNER_ID).build();
            when(piggyBankRepository.findByIdAndUserIdForUpdate(PIGGY_BANK_ID, USER_ID))
                    .thenReturn(Optional.of(piggyBank));
            when(goalPlannerRepository.save(any(GoalPlanner.class))).thenReturn(savedPlanner);

            writer.createGoalPlanner(USER_ID, goalPlannerDto);

            assertNull(savedPlanner.getCompletedAt());
        }

        @Test
        void shouldThrowExceptionWhenPiggyBankDoesNotExist() {
            when(piggyBankRepository.findByIdAndUserIdForUpdate(PIGGY_BANK_ID, USER_ID))
                    .thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class, () -> writer.createGoalPlanner(USER_ID, goalPlannerDto));

            verifyNoInteractions(goalPlannerRepository);
        }

        @Test
        void shouldThrowExceptionWhenPlannerAlreadyExists() {
            piggyBank.setGoalPlanner(GoalPlanner.builder().id(GOAL_PLANNER_ID).build());
            when(piggyBankRepository.findByIdAndUserIdForUpdate(PIGGY_BANK_ID, USER_ID))
                    .thenReturn(Optional.of(piggyBank));

            assertThrows(EntityAlreadyExistsException.class, () -> writer.createGoalPlanner(USER_ID, goalPlannerDto));

            verify(goalPlannerRepository, never()).save(any(GoalPlanner.class));
        }
    }

    @Nested
    class CheckAndMarkGoalCompletion {

        private GoalPlanner goalPlanner;

        @BeforeEach
        void setUp() {
            goalPlanner = GoalPlanner.builder().build();
            piggyBank.setGoalPlanner(goalPlanner);
        }

        @Test
        void shouldMarkPlannerCompletedWhenAmountReachesGoal() {
            piggyBank.setAmount(GOAL_AMOUNT);

            writer.checkAndMarkGoalCompletion(piggyBank);

            assertNotNull(goalPlanner.getCompletedAt());
        }

        @Test
        void shouldClearCompletionWhenAmountFallsBelowGoal() {
            LocalDateTime completedAt = LocalDateTime.of(2026, 1, 1, 12, 0);
            goalPlanner.setCompletedAt(completedAt);
            piggyBank.setAmount(new BigDecimal("999.99"));

            writer.checkAndMarkGoalCompletion(piggyBank);

            assertNull(goalPlanner.getCompletedAt());
        }

        @Test
        void shouldDoNothingWhenPlannerIsMissing() {
            piggyBank.setGoalPlanner(null);

            writer.checkAndMarkGoalCompletion(piggyBank);

            assertNull(piggyBank.getGoalPlanner());
        }
    }
}
