package com.finovara.financeservice.util.transaction.piggybank;

import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.sharedaccount.piggybank.model.SharedPiggyBank;
import com.finovara.financeservice.util.transaction.piggybank.PiggyBankCheckGoalCompletion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PiggyBankCheckGoalCompletionTest {

    private PiggyBank piggyBank;

    @BeforeEach
    void setUp() {
        piggyBank = new PiggyBank();
        piggyBank.setAmount(new BigDecimal("150.00"));
    }

    @Nested
    class IsGoalCompleted {

        @Test
        void shouldReturnFalseWhenGoalAmountIsNull() {
            piggyBank.setGoalAmount(null);

            boolean result = PiggyBankCheckGoalCompletion.isGoalCompleted(piggyBank);

            assertFalse(result);
        }

        @Test
        void shouldReturnFalseWhenAmountIsLessThanGoalAmount() {
            piggyBank.setGoalAmount(new BigDecimal("200.00"));
            boolean result = PiggyBankCheckGoalCompletion.isGoalCompleted(piggyBank);

            assertFalse(result);
        }

        @Test
        void shouldReturnTrueWhenAmountEqualsGoalAmount() {
            piggyBank.setGoalAmount(new BigDecimal("150.00"));
            boolean result = PiggyBankCheckGoalCompletion.isGoalCompleted(piggyBank);

            assertTrue(result);
        }

        @Test
        void shouldReturnTrueWhenAmountIsGreaterThanGoalAmount() {
            piggyBank.setGoalAmount(new BigDecimal("100.00"));
            boolean result = PiggyBankCheckGoalCompletion.isGoalCompleted(piggyBank);

            assertTrue(result);
        }
    }

    @Nested
    class IsSharedPiggyBankGoalCompleted {

        @Test
        void shouldReturnFalseWhenGoalAmountIsNull() {
            SharedPiggyBank sharedPiggyBank = new SharedPiggyBank();
            sharedPiggyBank.setAmount(new BigDecimal("150.00"));
            sharedPiggyBank.setGoalAmount(null);

            boolean result = PiggyBankCheckGoalCompletion.isSharedPiggyBankGoalCompleted(sharedPiggyBank);

            assertFalse(result);
        }

        @Test
        void shouldReturnFalseWhenAmountIsLessThanGoalAmount() {
            SharedPiggyBank sharedPiggyBank = new SharedPiggyBank();
            sharedPiggyBank.setAmount(new BigDecimal("150.00"));
            sharedPiggyBank.setGoalAmount(new BigDecimal("200.00"));

            boolean result = PiggyBankCheckGoalCompletion.isSharedPiggyBankGoalCompleted(sharedPiggyBank);

            assertFalse(result);
        }

        @Test
        void shouldReturnTrueWhenAmountEqualsGoalAmount() {
            SharedPiggyBank sharedPiggyBank = new SharedPiggyBank();
            sharedPiggyBank.setAmount(new BigDecimal("150.00"));
            sharedPiggyBank.setGoalAmount(new BigDecimal("150.00"));

            boolean result = PiggyBankCheckGoalCompletion.isSharedPiggyBankGoalCompleted(sharedPiggyBank);

            assertTrue(result);
        }

        @Test
        void shouldReturnTrueWhenAmountIsGreaterThanGoalAmount() {
            SharedPiggyBank sharedPiggyBank = new SharedPiggyBank();
            sharedPiggyBank.setAmount(new BigDecimal("150.00"));
            sharedPiggyBank.setGoalAmount(new BigDecimal("100.00"));

            boolean result = PiggyBankCheckGoalCompletion.isSharedPiggyBankGoalCompleted(sharedPiggyBank);

            assertTrue(result);
        }
    }
}