package com.finovara.reportservice.savingsplan.service;

import com.finovara.reportservice.savingsplan.service.money.NumberMath;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NumberMathTest {

    private final NumberMath numberMath = new NumberMath();

    @Nested
    class CalculateTypicalAmount {

        @Test
        void shouldFindTypicalAmountForEvenListWhenValuesAreUnordered() {
            List<BigDecimal> values = values("3", "1");

            BigDecimal result = numberMath.calculateTypicalAmount(values);

            assertEquals(0, result.compareTo(new BigDecimal("2.00")));
        }

        @Test
        void shouldFindTypicalAmountForOddListWhenValuesAreUnordered() {
            List<BigDecimal> values = values("3", "1", "2");

            BigDecimal result = numberMath.calculateTypicalAmount(values);

            assertEquals(0, result.compareTo(new BigDecimal("2.00")));
        }

        @Test
        void shouldReturnZeroWhenListIsEmpty() {
            BigDecimal result = numberMath.calculateTypicalAmount(List.of());

            assertEquals(0, result.compareTo(BigDecimal.ZERO));
        }

        @Test
        void shouldKeepSingleValueWhenListHasOneValue() {
            BigDecimal result = numberMath.calculateTypicalAmount(values("4.25"));

            assertEquals(0, result.compareTo(new BigDecimal("4.25")));
        }
    }

    @Nested
    class CalculateAverageAmount {

        @Test
        void shouldAverageAllValuesWhenListHasMultipleValues() {
            BigDecimal result = numberMath.calculateAverageAmount(values("1", "2", "3"));

            assertEquals(0, result.compareTo(new BigDecimal("2.00")));
        }

        @Test
        void shouldAverageSingleValueWhenListHasOneValue() {
            BigDecimal result = numberMath.calculateAverageAmount(values("4.25"));

            assertEquals(0, result.compareTo(new BigDecimal("4.25")));
        }

        @Test
        void shouldReturnZeroWhenListIsEmpty() {
            BigDecimal result = numberMath.calculateAverageAmount(List.of());

            assertEquals(0, result.compareTo(BigDecimal.ZERO));
        }
    }

    @Nested
    class CalculateLowRevenue {

        @Test
        void shouldInterpolateLowRevenueWhenLowerQuartileFallsBetweenMonths() {
            BigDecimal result = numberMath.calculateLowRevenue(values("3000", "1000", "2000"));

            assertEquals(0, result.compareTo(new BigDecimal("1500.00")));
        }

        @Test
        void shouldKeepSingleValueWhenListHasOneValue() {
            BigDecimal result = numberMath.calculateLowRevenue(values("4.25"));

            assertEquals(0, result.compareTo(new BigDecimal("4.25")));
        }

        @Test
        void shouldReturnZeroWhenListIsEmpty() {
            BigDecimal result = numberMath.calculateLowRevenue(List.of());

            assertEquals(0, result.compareTo(BigDecimal.ZERO));
        }
    }

    @Nested
    class CalculateChangeRate {

        @Test
        void shouldReturnZeroWhenListIsEmpty() {
            BigDecimal result = numberMath.calculateChangeRate(List.of());

            assertEquals(0, result.compareTo(BigDecimal.ZERO));
        }

        @Test
        void shouldReturnZeroWhenListHasOneValue() {
            BigDecimal result = numberMath.calculateChangeRate(values("100"));

            assertEquals(0, result.compareTo(BigDecimal.ZERO));
        }

        @Test
        void shouldReturnZeroWhenAverageIsZero() {
            BigDecimal result = numberMath.calculateChangeRate(values("0", "0"));

            assertEquals(0, result.compareTo(BigDecimal.ZERO));
        }

        @Test
        void shouldReturnZeroWhenValuesAreConstant() {
            BigDecimal result = numberMath.calculateChangeRate(values("100", "100", "100"));

            assertEquals(0, result.compareTo(BigDecimal.ZERO));
        }

        @Test
        void shouldCalculateChangeRateWhenValuesVary() {
            BigDecimal result = numberMath.calculateChangeRate(values("100", "200"));

            assertTrue(result.compareTo(BigDecimal.ZERO) > 0);
        }
    }

    private List<BigDecimal> values(String... values) {
        return Arrays.stream(values).map(BigDecimal::new).toList();
    }
}
