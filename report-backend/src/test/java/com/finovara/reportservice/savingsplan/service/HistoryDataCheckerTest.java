package com.finovara.reportservice.savingsplan.service;

import com.finovara.contracts.mainaccount.report.savingsplan.dto.SavingsPlanMonthDto;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.reportservice.savingsplan.dto.response.model.DataQuality;
import com.finovara.reportservice.savingsplan.service.history.HistoryDataChecker;
import com.finovara.reportservice.savingsplan.service.money.NumberMath;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HistoryDataCheckerTest {

    private final HistoryDataChecker checker = new HistoryDataChecker(new NumberMath());

    @Nested
    class CheckHistoryQuality {

        @Test
        void shouldRateFewerThanThreeMonthsAsLowWhenRevenueHistoryIsShort() {
            List<SavingsPlanMonthDto> monthlyData = monthlyData(
                    new String[]{"1000", "1000"},
                    new String[]{"0", "0"});

            DataQuality result = checker.checkHistoryQuality(monthlyData, revenues(monthlyData));

            assertEquals(DataQuality.LOW, result);
        }

        @Test
        void shouldRateThreeOrFourSteadyMonthsAsMediumWhenHistoryHasModerateLength() {
            List<SavingsPlanMonthDto> threeMonths = monthlyData(
                    new String[]{"1000", "1000", "1000"},
                    new String[]{"0", "0", "0"});
            List<SavingsPlanMonthDto> fourMonths = monthlyData(
                    new String[]{"1000", "1000", "1000", "1000"},
                    new String[]{"0", "0", "0", "0"});

            DataQuality threeMonthResult = checker.checkHistoryQuality(threeMonths, revenues(threeMonths));
            DataQuality fourMonthResult = checker.checkHistoryQuality(fourMonths, revenues(fourMonths));

            assertEquals(DataQuality.MEDIUM, threeMonthResult);
            assertEquals(DataQuality.MEDIUM, fourMonthResult);
        }

        @Test
        void shouldRateFiveSteadyMonthsAsHighWhenHistoryIsLongEnough() {
            List<SavingsPlanMonthDto> monthlyData = monthlyData(
                    new String[]{"1000", "1000", "1000", "1000", "1000"},
                    new String[]{"0", "0", "0", "0", "0"});

            DataQuality result = checker.checkHistoryQuality(monthlyData, revenues(monthlyData));

            assertEquals(DataQuality.HIGH, result);
        }

        @Test
        void shouldRateLargeRevenueChangesAsLowWhenHistoryIsLongEnough() {
            List<SavingsPlanMonthDto> monthlyData = monthlyData(
                    new String[]{"1000", "1000", "1000", "1000", "1000", "10000"},
                    new String[]{"0", "0", "0", "0", "0", "0"});

            DataQuality result = checker.checkHistoryQuality(monthlyData, revenues(monthlyData));

            assertEquals(DataQuality.LOW, result);
        }

        @Test
        void shouldRateLargeExpenseChangesAsLowWhenRevenueIsSteady() {
            List<SavingsPlanMonthDto> monthlyData = monthlyData(
                    new String[]{"1000", "1000", "1000", "1000", "1000"},
                    new String[]{"0", "0", "0", "0", "10000"});

            DataQuality result = checker.checkHistoryQuality(monthlyData, revenues(monthlyData));

            assertEquals(DataQuality.LOW, result);
        }

        @Test
        void shouldCountExpenseOnlyMonthsAsHistoryWhenRevenueIsZero() {
            List<SavingsPlanMonthDto> monthlyData = monthlyData(
                    new String[]{"0", "0", "0"},
                    new String[]{"100", "100", "100"});

            DataQuality result = checker.checkHistoryQuality(monthlyData, revenues(monthlyData));

            assertEquals(DataQuality.MEDIUM, result);
        }
    }

    private List<SavingsPlanMonthDto> monthlyData(String[] revenues, String[] expenses) {
        return IntStream.range(0, revenues.length)
                .mapToObj(index -> new SavingsPlanMonthDto(
                        LocalDate.of(2026, 1, 1).plusMonths(index),
                        new BigDecimal(revenues[index]),
                        Map.of(ExpenseCategory.FOOD, new BigDecimal(expenses[index]))))
                .toList();
    }

    private List<BigDecimal> revenues(List<SavingsPlanMonthDto> monthlyData) {
        return monthlyData.stream().map(SavingsPlanMonthDto::revenue).toList();
    }
}
