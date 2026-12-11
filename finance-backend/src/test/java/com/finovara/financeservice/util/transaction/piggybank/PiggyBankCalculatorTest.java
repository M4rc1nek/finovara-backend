package com.finovara.financeservice.util.transaction.piggybank;

import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.sharedaccount.piggybank.model.SharedPiggyBank;
import java.math.BigDecimal;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PiggyBankCalculatorTest {

    @Nested
    class CalculateProgress {

        @Test
        void shouldCalculateProgressWhenPiggyBankHasGoalAmount() {
            PiggyBank piggyBank = new PiggyBank();
            piggyBank.setAmount(BigDecimal.valueOf(250));
            piggyBank.setGoalAmount(BigDecimal.valueOf(1000));

            Double progress = PiggyBankCalculator.calculateProgress(piggyBank);

            assertEquals(25.0, progress, 0.0);
        }

        @Test
        void shouldReturnZeroWhenGoalAmountIsZeroForPiggyBank() {
            PiggyBank piggyBank = new PiggyBank();
            piggyBank.setAmount(BigDecimal.valueOf(100));
            piggyBank.setGoalAmount(BigDecimal.ZERO);

            Double progress = PiggyBankCalculator.calculateProgress(piggyBank);

            assertEquals(0.0, progress, 0.0);
        }

        @Test
        void shouldReturnZeroWhenGoalAmountIsNullForPiggyBank() {
            PiggyBank piggyBank = new PiggyBank();
            piggyBank.setAmount(BigDecimal.valueOf(100));
            piggyBank.setGoalAmount(null);

            Double progress = PiggyBankCalculator.calculateProgress(piggyBank);

            assertEquals(0.0, progress, 0.0);
        }

        @Test
        void shouldRoundProgressToTwoDecimalPlacesWhenResultHasMorePrecision() {
            PiggyBank piggyBank = new PiggyBank();
            piggyBank.setAmount(BigDecimal.ONE);
            piggyBank.setGoalAmount(BigDecimal.valueOf(3));

            Double progress = PiggyBankCalculator.calculateProgress(piggyBank);

            assertEquals(33.33, progress, 0.0);
        }
    }

    @Nested
    class CalculateSharedPiggyBankProgress {

        @Test
        void shouldCalculateProgressWhenSharedPiggyBankHasGoalAmount() {
            SharedPiggyBank sharedPiggyBank = new SharedPiggyBank();
            sharedPiggyBank.setAmount(BigDecimal.valueOf(500));
            sharedPiggyBank.setGoalAmount(BigDecimal.valueOf(1000));

            Double progress = PiggyBankCalculator.calculateSharedPiggyBankProgress(sharedPiggyBank);

            assertEquals(50.0, progress, 0.0);
        }

        @Test
        void shouldReturnZeroWhenGoalAmountIsZeroForSharedPiggyBank() {
            SharedPiggyBank sharedPiggyBank = new SharedPiggyBank();
            sharedPiggyBank.setAmount(BigDecimal.valueOf(100));
            sharedPiggyBank.setGoalAmount(BigDecimal.ZERO);

            Double progress = PiggyBankCalculator.calculateSharedPiggyBankProgress(sharedPiggyBank);

            assertEquals(0.0, progress, 0.0);
        }

        @Test
        void shouldReturnZeroWhenGoalAmountIsNullForSharedPiggyBank() {
            SharedPiggyBank sharedPiggyBank = new SharedPiggyBank();
            sharedPiggyBank.setAmount(BigDecimal.valueOf(100));
            sharedPiggyBank.setGoalAmount(null);

            Double progress = PiggyBankCalculator.calculateSharedPiggyBankProgress(sharedPiggyBank);

            assertEquals(0.0, progress, 0.0);
        }
    }
}
