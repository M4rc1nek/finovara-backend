package com.finovara.financeservice.settings.piggybank.completion.service;

import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.piggybank.completion.dto.GoalCompletionDto;
import com.finovara.financeservice.settings.piggybank.completion.model.GoalCompletionStrategy;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import com.finovara.financeservice.util.wallet.WalletManagerService;
import com.finovara.financeservice.util.settings.recurring.RecurringSettingsManager;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.repository.WalletRepository;
import org.junit.jupiter.api.Nested;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoalCompletionServiceTest {

    @Mock
    private PiggyBankManagerService piggyBankManagerService;
    @Mock
    private PiggyBankRepository piggyBankRepository;
    @Mock
    private WalletManagerService walletManagerService;
    @Mock
    private GoalCompletionCore goalCompletionCore;
    @Mock
    private WalletRepository walletRepository;
    @Mock
    private RecurringSettingsRepository recurringSettingsRepository;
    @Mock
    private RecurringSettingsManager recurringSettingsManager;

    @Mock
    private AuthBackendClient authBackendClient;

    @Mock
    private AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Mock
    private GoalCompletionWriter goalCompletionWriter;

    @InjectMocks
    private GoalCompletionService goalCompletionService;

    private static final Long USER_ID = 1L;


    @Nested
    class AddGoalCompletion {
        @Test
        void shouldThrowExceptionWhenGoalNotSet() {
            PiggyBank piggyBank = createPiggyBank(null, null, null);

            when(piggyBankManagerService.getPiggyBankForUpdateOrThrow(1L, USER_ID)).thenReturn(piggyBank);

            GoalCompletionDto dto = new GoalCompletionDto(GoalCompletionStrategy.WITHDRAW_AND_KEEP, null);

            assertThrows(InvalidInputException.class, () -> goalCompletionService.saveGoalCompletion(1L, USER_ID, dto));
        }

        @Test
        void shouldSaveGoalCompletionStrategyWhenInputIsValid() {
            PiggyBank piggyBank = createPiggyBank(BigDecimal.valueOf(100), BigDecimal.valueOf(1000), null);

            when(piggyBankManagerService.getPiggyBankForUpdateOrThrow(1L, USER_ID)).thenReturn(piggyBank);

            GoalCompletionDto dto = new GoalCompletionDto(GoalCompletionStrategy.WITHDRAW_AND_KEEP, null);

            goalCompletionService.saveGoalCompletion(1L, USER_ID, dto);

            assertEquals(GoalCompletionStrategy.WITHDRAW_AND_KEEP, piggyBank.getSettings().getGoalCompletionStrategy());

            verify(piggyBankRepository).save(piggyBank);
        }

    }

    @Nested
    class setGoalCompletion {

        @Test
        void shouldSetGoalCompletionStrategyWhenInputIsValid() {
            GoalCompletionDto dto = new GoalCompletionDto(GoalCompletionStrategy.WITHDRAW_AND_DELETE, null);

            goalCompletionService.setGoalCompletion(USER_ID, 1L, dto);

            verify(goalCompletionWriter).setStrategy(USER_ID, 1L, dto);
        }

    }

    @Nested
    class HandleGoalCompletion {

        @Test
        void shouldNotCallCoreWhenGoalNotReached() {
            Wallet wallet = createWallet();
            PiggyBank piggyBank = createPiggyBank(BigDecimal.valueOf(100), BigDecimal.valueOf(200), GoalCompletionStrategy.WITHDRAW_AND_KEEP);

            when(walletManagerService.getWalletForUpdateOrThrow(USER_ID)).thenReturn(wallet);
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(USER_ID)).thenReturn(List.of(piggyBank));

            goalCompletionService.handleGoalCompletion(USER_ID);

            verify(goalCompletionCore, never()).apply(anyLong(), any(), any(), any(), any());

            verify(walletRepository).save(wallet);
        }

        @Test
        void shouldCallCoreWhenGoalReached() {
            Wallet wallet = createWallet();
            PiggyBank piggyBank = createPiggyBank(BigDecimal.valueOf(200), BigDecimal.valueOf(200), GoalCompletionStrategy.WITHDRAW_AND_KEEP);

            when(walletManagerService.getWalletForUpdateOrThrow(USER_ID)).thenReturn(wallet);
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(USER_ID)).thenReturn(List.of(piggyBank));

            goalCompletionService.handleGoalCompletion(USER_ID);

            verify(goalCompletionCore).apply(eq(USER_ID), eq(piggyBank), eq(wallet),
                    eq(GoalCompletionStrategy.WITHDRAW_AND_KEEP), isNull());

            verify(walletRepository).save(wallet);
        }

        @Test
        void shouldUseNoneWhenStrategyNull() {
            Wallet wallet = createWallet();
            PiggyBank piggyBank = createPiggyBank(BigDecimal.valueOf(200), BigDecimal.valueOf(200), null);

            when(walletManagerService.getWalletForUpdateOrThrow(USER_ID)).thenReturn(wallet);
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(USER_ID)).thenReturn(List.of(piggyBank));

            goalCompletionService.handleGoalCompletion(USER_ID);

            verify(goalCompletionCore).apply(eq(USER_ID), eq(piggyBank), eq(wallet),
                    eq(GoalCompletionStrategy.NONE), isNull());
        }

        @Test
        void shouldHandleAllPiggyBanksWhenMultipleGoalsAreReached() {
            Wallet wallet = createWallet();

            PiggyBank first = createPiggyBank(BigDecimal.valueOf(200), BigDecimal.valueOf(200), GoalCompletionStrategy.WITHDRAW_AND_KEEP);

            PiggyBank second = createPiggyBank(BigDecimal.valueOf(200), BigDecimal.valueOf(200), GoalCompletionStrategy.NONE);

            when(walletManagerService.getWalletForUpdateOrThrow(USER_ID)).thenReturn(wallet);
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(USER_ID)).thenReturn(List.of(first, second));

            goalCompletionService.handleGoalCompletion(USER_ID);

            verify(goalCompletionCore, times(2)).apply(anyLong(), any(), any(), any(), any());

            verify(walletRepository).save(wallet);
        }

        @Test
        void shouldLoadRecurringSettingsOnceWhenMultipleGoalsAreCompleted() {
            Wallet wallet = createWallet();
            PiggyBank first = createPiggyBank(BigDecimal.valueOf(200), BigDecimal.valueOf(200),
                    GoalCompletionStrategy.WITHDRAW_AND_DELETE);
            first.setId(11L);
            PiggyBank second = createPiggyBank(BigDecimal.valueOf(300), BigDecimal.valueOf(300),
                    GoalCompletionStrategy.WITHDRAW_AND_DELETE);
            second.setId(12L);
            RecurringSettings firstSettings = RecurringSettings.builder().piggyBankId(11L).build();
            RecurringSettings secondSettings = RecurringSettings.builder().piggyBankId(12L).build();

            when(walletManagerService.getWalletForUpdateOrThrow(USER_ID)).thenReturn(wallet);
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(USER_ID)).thenReturn(List.of(first, second));
            when(recurringSettingsManager.getAllByPiggyBankIds(List.of(11L, 12L)))
                    .thenReturn(List.of(firstSettings, secondSettings));

            goalCompletionService.handleGoalCompletion(USER_ID);

            verify(recurringSettingsManager).getAllByPiggyBankIds(List.of(11L, 12L));
            verify(goalCompletionCore).apply(USER_ID, first, wallet, GoalCompletionStrategy.WITHDRAW_AND_DELETE,
                    firstSettings);
            verify(goalCompletionCore).apply(USER_ID, second, wallet, GoalCompletionStrategy.WITHDRAW_AND_DELETE,
                    secondSettings);
        }

    }

    @Nested
    class GetGoalCompletion {

        @Test
        void shouldReturnStrategyWhenPiggyBankSettingsExist() {
            PiggyBank piggyBank = createPiggyBank(BigDecimal.valueOf(200), BigDecimal.valueOf(200), GoalCompletionStrategy.WITHDRAW_AND_KEEP);

            when(piggyBankManagerService.getPiggyBankByUserIdOrThrow(1L, USER_ID)).thenReturn(piggyBank);

            GoalCompletionDto result = goalCompletionService.getCompletionDto(USER_ID, 1L);

            assertEquals(GoalCompletionStrategy.WITHDRAW_AND_KEEP, result.strategy());
        }

    }

    private Wallet createWallet() {
        Wallet wallet = Wallet.create(USER_ID);
        wallet.deposit(BigDecimal.valueOf(500));
        return wallet;
    }

    private PiggyBank createPiggyBank(BigDecimal amount, BigDecimal goal, GoalCompletionStrategy strategy) {
        PiggyBank piggyBank = new PiggyBank();
        piggyBank.setId(1L);
        PiggyBankSettings settings = new PiggyBankSettings();

        piggyBank.setAmount(amount);
        piggyBank.setGoalAmount(goal);
        settings.setGoalCompletionStrategy(strategy);

        piggyBank.setSettings(settings);
        return piggyBank;
    }
}
