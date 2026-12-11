package com.finovara.financeservice.settings.piggybank.autopayments.service;

import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.PiggyBankActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.settings.piggybank.autopayments.model.PiggyBankAutomationMode;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AutoPaymentsCoreTest {

    @Mock
    private OutboxService outboxService;

    @Mock
    private WalletService walletService;

    @InjectMocks
    private AutoPaymentsCore autoPaymentsCore;

    private static final Long USER_ID = 1L;

    private PiggyBank piggyBank;
    private Wallet wallet;

    @BeforeEach
    void setup() {
        piggyBank = new PiggyBank();
        piggyBank.setId(2L);
        piggyBank.setAmount(BigDecimal.valueOf(100));

        wallet = Wallet.create(1L);
        wallet.deposit(BigDecimal.valueOf(500));
    }


    @Nested
    class Process {

        @Test
        void shouldApplyFullAmountWhenWalletHasSufficientBalance() {
            autoPaymentsCore.process(USER_ID, piggyBank, wallet, BigDecimal.valueOf(200), PiggyBankAutomationMode.APPLY);

            assertEquals(0, piggyBank.getAmount().compareTo(new BigDecimal("300")));
            assertEquals(0, wallet.getBalance().compareTo(new BigDecimal("300")));

            ArgumentCaptor<PiggyBankActivityEvent> eventCaptor = ArgumentCaptor.forClass(PiggyBankActivityEvent.class);
            verify(outboxService).save(eq("PiggyBank"), eq("2"), eq("piggybank.transaction.created"), eventCaptor.capture());
            assertEquals(PiggyBankActivityType.AMOUNT_ADDED_TO_PIGGY_BANK_BY_SETTING, eventCaptor.getValue().type());
        }

        @Test
        void shouldApplyOnlyAvailableBalanceWhenWalletBalanceIsInsufficient() {
            wallet.withdraw(BigDecimal.valueOf(450));

            autoPaymentsCore.process(USER_ID, piggyBank, wallet, BigDecimal.valueOf(200), PiggyBankAutomationMode.APPLY);

            assertEquals(0, piggyBank.getAmount().compareTo(new BigDecimal("150")));
            assertEquals(0, wallet.getBalance().compareTo(BigDecimal.ZERO));

            ArgumentCaptor<PiggyBankActivityEvent> eventCaptor = ArgumentCaptor.forClass(PiggyBankActivityEvent.class);
            verify(outboxService).save(eq("PiggyBank"), eq("2"), eq("piggybank.transaction.created"), eventCaptor.capture());
            assertEquals(PiggyBankActivityType.AMOUNT_ADDED_TO_PIGGY_BANK_BY_SETTING, eventCaptor.getValue().type());
        }

        @Test
        void shouldApplyZeroWhenWalletIsEmpty() {
            wallet.withdraw(BigDecimal.valueOf(500));

            autoPaymentsCore.process(USER_ID, piggyBank, wallet, BigDecimal.valueOf(200), PiggyBankAutomationMode.APPLY);

            assertEquals(0, piggyBank.getAmount().compareTo(new BigDecimal("100")));
            assertEquals(0, wallet.getBalance().compareTo(BigDecimal.ZERO));

            verifyNoInteractions(outboxService, walletService);
        }

        @Test
        void shouldRollbackFullAmountWhenPiggyBankHasSufficientBalance() {
            autoPaymentsCore.process(USER_ID, piggyBank, wallet, BigDecimal.valueOf(50), PiggyBankAutomationMode.ROLLBACK);

            assertEquals(0, piggyBank.getAmount().compareTo(new BigDecimal("50")));
            assertEquals(0, wallet.getBalance().compareTo(new BigDecimal("550")));

            ArgumentCaptor<PiggyBankActivityEvent> eventCaptor = ArgumentCaptor.forClass(PiggyBankActivityEvent.class);
            verify(outboxService).save(eq("PiggyBank"), eq("2"), eq("piggybank.transaction.created"), eventCaptor.capture());
            assertEquals(PiggyBankActivityType.AMOUNT_REMOVED_FROM_PIGGY_BANK_BY_SETTING, eventCaptor.getValue().type());
        }

        @Test
        void shouldRollbackOnlyAvailableAmountWhenRequestedAmountExceedsPiggyBankBalance() {
            autoPaymentsCore.process(USER_ID, piggyBank, wallet, BigDecimal.valueOf(200), PiggyBankAutomationMode.ROLLBACK);

            assertEquals(0, piggyBank.getAmount().compareTo(BigDecimal.ZERO));
            assertEquals(0, wallet.getBalance().compareTo(new BigDecimal("600")));

            ArgumentCaptor<PiggyBankActivityEvent> eventCaptor = ArgumentCaptor.forClass(PiggyBankActivityEvent.class);
            verify(outboxService).save(eq("PiggyBank"), eq("2"), eq("piggybank.transaction.created"), eventCaptor.capture());
            assertEquals(PiggyBankActivityType.AMOUNT_REMOVED_FROM_PIGGY_BANK_BY_SETTING, eventCaptor.getValue().type());
        }

        @Test
        void shouldRollbackZeroWhenPiggyBankIsEmpty() {
            piggyBank.setAmount(BigDecimal.ZERO);

            autoPaymentsCore.process(USER_ID, piggyBank, wallet, BigDecimal.valueOf(200), PiggyBankAutomationMode.ROLLBACK);

            assertEquals(0, piggyBank.getAmount().compareTo(BigDecimal.ZERO));
            assertEquals(0, wallet.getBalance().compareTo(new BigDecimal("500")));

            verifyNoInteractions(outboxService, walletService);
        }

        @Test
        void shouldThrowExceptionWhenAutomationAmountIsNegative() {
            assertThrows(IllegalArgumentException.class,
                    () -> autoPaymentsCore.process(USER_ID, piggyBank, wallet,
                            BigDecimal.valueOf(-1), PiggyBankAutomationMode.APPLY));
        }
    }
}