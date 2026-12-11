package com.finovara.financeservice.util.percentage;

import com.finovara.contracts.util.calculate.CalculatePercentage;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.finovara.contracts.util.calculate.CalculatePercentage.calculatePercentage;
import static com.finovara.contracts.util.calculate.CalculatePercentage.calculateValueFromPercentage;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CalculatePercentageTest {

    @Nested
    class CalculatePercentage {
        @Test
        void shouldReturnPercentageWhenAmountAndTotalAreProvided() {
            BigDecimal result = calculatePercentage(BigDecimal.valueOf(50), BigDecimal.valueOf(200));

            assertEquals(0, new BigDecimal("25.00").compareTo(result));
        }

        @Test
        void shouldReturnZeroWhenPartIsNull() {
            BigDecimal result = calculatePercentage(null, BigDecimal.valueOf(200));

            assertEquals(0, BigDecimal.ZERO.compareTo(result));
        }

        @Test
        void shouldReturnZeroWhenTotalIsNull() {
            BigDecimal result = calculatePercentage(BigDecimal.valueOf(50), null);

            assertEquals(0, BigDecimal.ZERO.compareTo(result));
        }

        @Test
        void shouldReturnZeroWhenTotalIsZero() {
            BigDecimal result = calculatePercentage(BigDecimal.valueOf(50), BigDecimal.ZERO);

            assertEquals(0, BigDecimal.ZERO.compareTo(result));
        }
    }

    @Nested
    class CalculateValueFromPercentage {
        @Test
        void shouldReturnValueWhenPercentageAndTotalAreProvided() {
            BigDecimal result = calculateValueFromPercentage(BigDecimal.valueOf(200), BigDecimal.valueOf(25));

            assertEquals(0, new BigDecimal("50.00").compareTo(result));
        }

        @Test
        void shouldReturnZeroWhenAmountIsNull() {
            BigDecimal result = calculateValueFromPercentage(null, BigDecimal.valueOf(25));

            assertEquals(0, BigDecimal.ZERO.compareTo(result));
        }

        @Test
        void shouldReturnZeroWhenPercentageIsNull() {
            BigDecimal result = calculateValueFromPercentage(BigDecimal.valueOf(200), null);

            assertEquals(0, BigDecimal.ZERO.compareTo(result));
        }

        @Test
        void shouldReturnZeroWhenPercentageIsZero() {
            BigDecimal result = calculateValueFromPercentage(BigDecimal.valueOf(200), BigDecimal.ZERO);

            assertEquals(0, BigDecimal.ZERO.compareTo(result));
        }

        @Test
        void shouldReturnCorrectValueWhenPercentageIsGreaterThan100() {
            BigDecimal result = calculateValueFromPercentage(BigDecimal.valueOf(200), BigDecimal.valueOf(150));

            assertEquals(0, new BigDecimal("300.00").compareTo(result));
        }

        @Test
        void shouldReturnZeroWhenBothAreNull() {
            BigDecimal result = calculateValueFromPercentage(null, null);

            assertEquals(0, BigDecimal.ZERO.compareTo(result));
        }
    }
}