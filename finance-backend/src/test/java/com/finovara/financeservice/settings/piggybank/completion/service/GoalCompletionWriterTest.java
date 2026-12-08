package com.finovara.financeservice.settings.piggybank.completion.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.settings.piggybank.completion.dto.GoalCompletionDto;
import com.finovara.financeservice.settings.piggybank.completion.model.GoalCompletionStrategy;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GoalCompletionWriterTest {

    private static final Long USER_ID = 1L;
    private static final Long PIGGY_BANK_ID = 2L;

    @Mock
    private PiggyBankManagerService piggyBankManagerService;

    @InjectMocks
    private GoalCompletionWriter goalCompletionWriter;

    private PiggyBank piggyBank;

    @BeforeEach
    void setUp() {
        piggyBank = new PiggyBank();
        piggyBank.setSettings(new PiggyBankSettings());
        when(piggyBankManagerService.getPiggyBankForUpdateOrThrow(PIGGY_BANK_ID, USER_ID))
                .thenReturn(piggyBank);
    }

    @Nested
    class SetStrategy {

        @Test
        void shouldUpdateStrategyOnLockedPiggyBankWhenSettingGoalCompletion() {
            GoalCompletionDto dto = new GoalCompletionDto(GoalCompletionStrategy.WITHDRAW_AND_DELETE, null);

            goalCompletionWriter.setStrategy(USER_ID, PIGGY_BANK_ID, dto);

            assertEquals(GoalCompletionStrategy.WITHDRAW_AND_DELETE,
                    piggyBank.getSettings().getGoalCompletionStrategy());
            verify(piggyBankManagerService).getPiggyBankForUpdateOrThrow(PIGGY_BANK_ID, USER_ID);
        }
    }
}
