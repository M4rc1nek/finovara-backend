package com.finovara.financeservice.piggybank.goalplanner.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.piggybank.goalplanner.dto.GoalPlannerCompletionSummaryDto;
import com.finovara.financeservice.piggybank.goalplanner.dto.GoalPlannerDto;
import com.finovara.financeservice.piggybank.goalplanner.dto.GoalPlannerSummaryDto;
import com.finovara.financeservice.piggybank.goalplanner.mapper.GoalPlannerMapper;
import com.finovara.financeservice.piggybank.goalplanner.model.GoalPlanner;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GoalPlannerServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long PIGGY_BANK_ID = 10L;
    private static final LocalDateTime COMPLETED_AT = LocalDateTime.of(2024, 1, 1, 10, 0);
    @Mock
    private PiggyBankManagerService piggyBankManagerService;
    @Mock
    private GoalPlannerWriter goalPlannerWriter;
    @Mock
    private GoalPlannerMapper goalPlannerMapper;
    @Mock
    private GoalPlannerDto goalPlannerDto;
    @Mock
    private GoalPlannerSummaryDto goalPlannerSummaryDto;
    @Mock
    private GoalPlannerCompletionSummaryDto goalPlannerCompletionSummaryDto;

    @InjectMocks
    private GoalPlannerService service;

    private PiggyBank piggyBank;
    private GoalPlanner goalPlanner;

    @BeforeEach
    void setUp() {
        piggyBank = PiggyBank.builder()
                .id(PIGGY_BANK_ID)
                .userId(USER_ID)
                .build();
        goalPlanner = GoalPlanner.builder()
                .id(7L)
                .build();
    }

    @Nested
    class CreateGoalPlanner {

        @Test
        void shouldDelegateCreationWhenWriterIsCalled() {
            when(goalPlannerWriter.createGoalPlanner(USER_ID, goalPlannerDto)).thenReturn(7L);

            Long result = service.createGoalPlanner(USER_ID, goalPlannerDto);

            assertEquals(7L, result);
            verify(goalPlannerWriter).createGoalPlanner(USER_ID, goalPlannerDto);
        }

        @Test
        void shouldThrowExceptionWhenWriterFailsDuringCreation() {
            when(goalPlannerWriter.createGoalPlanner(USER_ID, goalPlannerDto))
                    .thenThrow(new RequestedEntityNotFoundException("Piggy bank not found"));

            assertThrows(RequestedEntityNotFoundException.class, () -> service.createGoalPlanner(USER_ID, goalPlannerDto));
        }
    }

    @Nested
    class GetGoalPlanner {

        @Test
        void shouldReturnGoalPlannerDtoWhenPlannerExists() {
            piggyBank.setGoalPlanner(goalPlanner);
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));
            when(goalPlannerMapper.toDto(goalPlanner, piggyBank)).thenReturn(goalPlannerDto);

            GoalPlannerDto result = service.getGoalPlanner(USER_ID, PIGGY_BANK_ID);

            assertSame(goalPlannerDto, result);
        }

        @Test
        void shouldThrowExceptionWhenPiggyBankDoesNotExist() {
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class, () -> service.getGoalPlanner(USER_ID, PIGGY_BANK_ID));

            verifyNoInteractions(goalPlannerMapper);
        }

        @Test
        void shouldThrowExceptionWhenGoalPlannerDoesNotExist() {
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));

            assertThrows(RequestedEntityNotFoundException.class, () -> service.getGoalPlanner(USER_ID, PIGGY_BANK_ID));

            verifyNoInteractions(goalPlannerMapper);
        }
    }

    @Nested
    class GetGoalPlannerSummary {

        @Test
        void shouldReturnSummaryDtoWhenPlannerExists() {
            piggyBank.setGoalPlanner(goalPlanner);
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));
            when(goalPlannerMapper.toSummaryDto(goalPlanner, piggyBank)).thenReturn(goalPlannerSummaryDto);

            GoalPlannerSummaryDto result = service.getGoalPlannerSummary(USER_ID, PIGGY_BANK_ID);

            assertSame(goalPlannerSummaryDto, result);
        }

        @Test
        void shouldThrowExceptionWhenPiggyBankDoesNotExist() {
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class, () -> service.getGoalPlannerSummary(USER_ID, PIGGY_BANK_ID));

            verifyNoInteractions(goalPlannerMapper);
        }

        @Test
        void shouldThrowExceptionWhenGoalPlannerDoesNotExist() {
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));

            assertThrows(RequestedEntityNotFoundException.class, () -> service.getGoalPlannerSummary(USER_ID, PIGGY_BANK_ID));

            verifyNoInteractions(goalPlannerMapper);
        }
    }

    @Nested
    class GetGoalCompletionSummary {

        @Test
        void shouldReturnCompletionDtoWhenGoalIsCompleted() {
            goalPlanner.setCompletedAt(COMPLETED_AT);
            piggyBank.setGoalPlanner(goalPlanner);
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));
            when(goalPlannerMapper.toCompletionDto(goalPlanner, piggyBank)).thenReturn(goalPlannerCompletionSummaryDto);

            GoalPlannerCompletionSummaryDto result = service.getGoalCompletionSummary(USER_ID, PIGGY_BANK_ID);

            assertSame(goalPlannerCompletionSummaryDto, result);
        }

        @Test
        void shouldThrowExceptionWhenGoalIsNotCompleted() {
            piggyBank.setGoalPlanner(goalPlanner);
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));

            assertThrows(RequestedEntityNotFoundException.class, () -> service.getGoalCompletionSummary(USER_ID, PIGGY_BANK_ID));

            verifyNoInteractions(goalPlannerMapper);
        }

        @Test
        void shouldThrowExceptionWhenPiggyBankDoesNotExist() {
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class, () -> service.getGoalCompletionSummary(USER_ID, PIGGY_BANK_ID));

            verifyNoInteractions(goalPlannerMapper);
        }

        @Test
        void shouldThrowExceptionWhenGoalPlannerDoesNotExist() {
            when(piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));

            assertThrows(RequestedEntityNotFoundException.class, () -> service.getGoalCompletionSummary(USER_ID, PIGGY_BANK_ID));

            verifyNoInteractions(goalPlannerMapper);
        }
    }

}