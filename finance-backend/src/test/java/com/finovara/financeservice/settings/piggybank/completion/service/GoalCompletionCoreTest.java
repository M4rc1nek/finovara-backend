package com.finovara.financeservice.settings.piggybank.completion.service;

import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.PiggyBankActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.piggybank.completion.model.GoalCompletionStrategy;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class GoalCompletionCoreTest {

    @Mock
    private OutboxService outboxService;

    @Mock
    private PiggyBankRepository piggyBankRepository;

    @Mock
    private WalletService walletService;

    @InjectMocks
    private GoalCompletionCore goalCompletionCore;

    private PiggyBank piggyBank;
    private Wallet wallet;

    private static final Long USER_ID = 1L;

    @BeforeEach
    void setup() {
        piggyBank = new PiggyBank();
        piggyBank.setId(10L);
        piggyBank.setAmount(BigDecimal.valueOf(200));

        wallet = Wallet.create(USER_ID);
        wallet.deposit(BigDecimal.valueOf(500));
    }

    @Nested
    class Apply {

        @Test
        void shouldDoNothingWhenStrategyIsNone() {
            goalCompletionCore.apply(USER_ID, piggyBank, wallet, GoalCompletionStrategy.NONE, null);

            assertEquals(BigDecimal.valueOf(500), wallet.getBalance());
            assertEquals(BigDecimal.valueOf(200), piggyBank.getAmount());

            verifyNoInteractions(outboxService, piggyBankRepository);
        }

        @Test
        void shouldTransferMoneyAndKeepPiggyBankWhenStrategyIsWithdrawAndKeep() {
            goalCompletionCore.apply(USER_ID, piggyBank, wallet, GoalCompletionStrategy.WITHDRAW_AND_KEEP, null);

            assertEquals(BigDecimal.valueOf(700), wallet.getBalance());
            assertEquals(BigDecimal.ZERO, piggyBank.getAmount());

            ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
            verify(outboxService).save(eq("PiggyBank"), eq(piggyBank.getId().toString()),
                    eq("piggybank.transaction.created"), eventCaptor.capture());
            assertEquals(PiggyBankActivityType.AMOUNT_REMOVED_FROM_PIGGY_BANK_BY_SETTING,
                    ((PiggyBankActivityEvent) eventCaptor.getValue()).type());

            verifyNoInteractions(piggyBankRepository);
        }

        @Test
        void shouldTransferMoneyAndDeletePiggyBankWhenStrategyIsWithdrawAndDelete() {
            goalCompletionCore.apply(USER_ID, piggyBank, wallet, GoalCompletionStrategy.WITHDRAW_AND_DELETE, null);

            assertEquals(BigDecimal.valueOf(700), wallet.getBalance());
            assertEquals(BigDecimal.ZERO, piggyBank.getAmount());

            verify(outboxService).save(eq("PiggyBank"), eq(piggyBank.getId().toString()),
                    eq("piggybank.transaction.created"), argThat(event ->
                            event instanceof PiggyBankActivityEvent activity
                                    && activity.type() == PiggyBankActivityType.AMOUNT_REMOVED_FROM_PIGGY_BANK_BY_SETTING));

            ArgumentCaptor<Object> outboxCaptor = ArgumentCaptor.forClass(Object.class);
            verify(outboxService).save(
                    eq("SharedPiggyBank"),
                    eq(piggyBank.getId().toString()),
                    eq("piggybank.transaction.created"),
                    outboxCaptor.capture()
            );
            PiggyBankActivityEvent deletedEvent = (PiggyBankActivityEvent) outboxCaptor.getValue();
            assertEquals(PiggyBankActivityType.DELETED_PIGGY_BANK, deletedEvent.type());

            verify(piggyBankRepository).delete(piggyBank);
        }

        @Test
        void shouldDisableRecurringSavingsWhenDeletingPiggyBank() {
            RecurringSettings settings = RecurringSettings.builder()
                    .enable(true)
                    .nextExecutionDate(LocalDate.now())
                    .build();

            goalCompletionCore.apply(USER_ID, piggyBank, wallet, GoalCompletionStrategy.WITHDRAW_AND_DELETE, settings);

            assertFalse(settings.isEnable());
            assertNull(settings.getNextExecutionDate());
            assertNull(settings.getPiggyBankId());
        }

        @Test
        void shouldNotTransferWhenAmountIsZero() {
            piggyBank.setAmount(BigDecimal.ZERO);

            goalCompletionCore.apply(USER_ID, piggyBank, wallet, GoalCompletionStrategy.WITHDRAW_AND_KEEP, null);

            assertEquals(BigDecimal.valueOf(500), wallet.getBalance());
            assertEquals(BigDecimal.ZERO, piggyBank.getAmount());

            verify(outboxService).save(eq("PiggyBank"), eq(piggyBank.getId().toString()),
                    eq("piggybank.transaction.created"), any(PiggyBankActivityEvent.class));
        }

        @Test
        void shouldNotTransferWhenAmountIsNull() {
            piggyBank.setAmount(null);

            goalCompletionCore.apply(USER_ID, piggyBank, wallet, GoalCompletionStrategy.WITHDRAW_AND_KEEP, null);

            assertEquals(BigDecimal.valueOf(500), wallet.getBalance());
            assertNull(piggyBank.getAmount());

            verify(outboxService).save(eq("PiggyBank"), eq(piggyBank.getId().toString()),
                    eq("piggybank.transaction.created"), any(PiggyBankActivityEvent.class));
        }
    }
}