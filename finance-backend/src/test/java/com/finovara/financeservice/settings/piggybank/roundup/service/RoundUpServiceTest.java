package com.finovara.financeservice.settings.piggybank.roundup.service;

import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.expense.model.Expense;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.piggybank.autopayments.model.PiggyBankAutomationMode;
import com.finovara.financeservice.settings.piggybank.completion.service.GoalCompletionService;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.settings.piggybank.roundup.dto.RoundUpDto;
import com.finovara.financeservice.util.transaction.expense.ExpenseManagerService;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import com.finovara.financeservice.util.wallet.WalletManagerService;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoundUpServiceTest {
    @Mock
    private PiggyBankManagerService piggyBankManagerService;
    @Mock
    private ExpenseManagerService expenseManagerService;
    @Mock
    private PiggyBankRepository piggyBankRepository;
    @Mock
    private WalletManagerService walletManagerService;
    @Mock
    private GoalCompletionService goalCompletionService;
    @Mock
    private RoundUpCore roundUpCore;

    @Mock
    private AuthBackendClient authBackendClient;

    @Mock
    private AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Mock
    private RoundUpWriter roundUpWriter;

    @InjectMocks
    private RoundUpService roundUpService;

    private final Long userId = 1L;
    private final Long piggyBankId = 1L;

    private PiggyBank piggyBank;
    private Wallet wallet;
    private Expense expense;

    @BeforeEach
    void setup() {
        wallet = Wallet.create(userId);
        wallet.deposit(BigDecimal.valueOf(500));

        expense = new Expense();
        expense.setAmount(BigDecimal.valueOf(123.45));

        piggyBank = new PiggyBank();
        piggyBank.setAmount(BigDecimal.valueOf(200));
        piggyBank.setSettings(new PiggyBankSettings());
    }

    @Nested
    class SaveRoundUp {
        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void shouldSaveRoundUpWhenSettingsAreProvided(boolean active) {
            RoundUpDto dto = new RoundUpDto(active, null);

            roundUpService.saveRoundUpPiggyBank(userId, piggyBankId, dto);

            verify(roundUpWriter).save(userId, piggyBankId, active);
        }
    }

    @Nested
    class GetRoundUp {
        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void shouldReturnRoundUpSettingsWhenPiggyBankExists(boolean active) {
            piggyBank.getSettings().setRoundUpActive(active);

            when(piggyBankManagerService.getPiggyBankByUserIdOrThrow(piggyBankId, userId)).thenReturn(piggyBank);

            RoundUpDto result = roundUpService.getRoundUp(userId, piggyBankId);

            assertEquals(active, result.roundUpActive());
        }
    }

    @Nested
    class HandleExpense {
        @BeforeEach
        void setupHandle() {
            when(expenseManagerService.getExpenseByUserIdOrThrow(anyLong(), eq(userId))).thenReturn(expense);
            when(walletManagerService.getWalletForUpdateOrThrow(userId)).thenReturn(wallet);

            piggyBank.getSettings().setRoundUpActive(true);
        }

        @Test
        void shouldApplyRoundUpWhenPiggyBankActive() {
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(userId)).thenReturn(List.of(piggyBank));

            roundUpService.handleExpenseForRoundUp(userId, 1L, PiggyBankAutomationMode.APPLY);

            verify(roundUpCore).process(eq(userId), eq(piggyBank), eq(wallet), any(), eq(PiggyBankAutomationMode.APPLY));
            verify(goalCompletionService).handleGoalCompletion(userId);
        }

        @Test
        void shouldRollbackRoundUpWhenPiggyBankActive() {
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(userId)).thenReturn(List.of(piggyBank));

            roundUpService.handleExpenseForRoundUp(userId, 1L, PiggyBankAutomationMode.ROLLBACK);

            verify(roundUpCore).process(eq(userId), eq(piggyBank), eq(wallet), any(), eq(PiggyBankAutomationMode.ROLLBACK));
            verify(goalCompletionService).handleGoalCompletion(userId);
        }

        @Test
        void shouldNotApplyRoundUpWhenNoPiggyBanksAvailable() {
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(userId)).thenReturn(List.of());

            roundUpService.handleExpenseForRoundUp(userId, 1L, PiggyBankAutomationMode.APPLY);

            verifyNoInteractions(roundUpCore);
        }

        @Test
        void shouldThrowExceptionWhenWalletMissing() {
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(userId)).thenReturn(List.of());

            when(walletManagerService.getWalletForUpdateOrThrow(userId)).thenThrow(new RequestedEntityNotFoundException("Wallet not found for this user"));

            assertThrows(RequestedEntityNotFoundException.class, () -> roundUpService.handleExpenseForRoundUp(userId, 1L, PiggyBankAutomationMode.APPLY));

            verifyNoInteractions(roundUpCore);
        }

        @Test
        void shouldNotApplyRoundUpWhenPiggyBankInactive() {
            piggyBank.getSettings().setRoundUpActive(false);

            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(userId)).thenReturn(List.of(piggyBank));

            roundUpService.handleExpenseForRoundUp(userId, 1L, PiggyBankAutomationMode.APPLY);

            verifyNoInteractions(roundUpCore);
            verify(goalCompletionService).handleGoalCompletion(userId);
        }
    }
}