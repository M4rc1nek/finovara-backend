package com.finovara.reportservice.savingsplan.service;

import com.finovara.contracts.mainaccount.report.savingsplan.dto.SavingsPlanMonthDto;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.reportservice.savingsplan.dto.request.RevenueType;
import com.finovara.reportservice.savingsplan.dto.request.SavingsPlanRequest;
import com.finovara.reportservice.savingsplan.dto.request.SavingsStrategy;
import com.finovara.reportservice.savingsplan.dto.response.SavingsPlanReport;
import com.finovara.reportservice.savingsplan.dto.response.model.GoalResult;
import com.finovara.reportservice.savingsplan.dto.response.model.OptionType;
import com.finovara.reportservice.savingsplan.mapper.SavingsPlanMapper;
import com.finovara.reportservice.savingsplan.service.calculation.SavingsPlanCalculator;
import com.finovara.reportservice.savingsplan.service.history.HistoryDataChecker;
import com.finovara.reportservice.savingsplan.service.history.SavingsPlanStatsService;
import com.finovara.reportservice.savingsplan.service.money.MoneyAmountCalculator;
import com.finovara.reportservice.savingsplan.service.money.NumberMath;
import com.finovara.reportservice.savingsplan.service.option.SavingsPlanOptionService;
import com.finovara.reportservice.savingsplan.service.validation.SavingsPlanValidator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SavingsPlanBehaviorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 22);
    private final NumberMath numberMath = new NumberMath();
    private final SavingsPlanCalculator calculator = new SavingsPlanCalculator(
            new SavingsPlanStatsService(numberMath, new HistoryDataChecker(numberMath)),
            new MoneyAmountCalculator(),
            new SavingsPlanOptionService(),
            new SavingsPlanMapper(),
            new SavingsPlanValidator());

    @Nested
    class Calculate {

        @Test
        void shouldReturnReachedGoalWhenCurrentSavingsMeetTarget() {
            SavingsPlanReport report = calculate(
                    "12000", "13000", "6000", "4800", RevenueType.STABLE, SavingsStrategy.BALANCED);

            assertEquals(GoalResult.CAN_REACH_GOAL, report.result());
            assertEquals(0, report.savingsPerMonth().compareTo(BigDecimal.ZERO));
        }

        @Test
        void shouldReachGoalWhenAvailableMoneyExceedsMonthlyNeed() {
            SavingsPlanReport report = calculate(
                    "8000", "2000", "6000", "4800", RevenueType.STABLE, SavingsStrategy.BALANCED);

            assertEquals(GoalResult.CAN_REACH_GOAL, report.result());
            assertEquals(0, report.neededPerMonth().compareTo(new BigDecimal("750.00")));
        }

        @Test
        void shouldReachGoalWhenAvailableMoneyEqualsMonthlyNeed() {
            SavingsPlanReport report = calculate(
                    "7680", "0", "6000", "4800", RevenueType.STABLE, SavingsStrategy.BALANCED);

            assertEquals(GoalResult.CAN_REACH_GOAL, report.result());
            assertEquals(0, report.neededPerMonth().compareTo(new BigDecimal("960.00")));
            assertEquals(0, report.availablePerMonth().compareTo(new BigDecimal("960.00")));
        }

        @Test
        void shouldReturnTwoOptionsWhenAvailableMoneyIsLessThanMonthlyNeed() {
            SavingsPlanReport report = calculate(
                    "12000", "2000", "6000", "5500", RevenueType.STABLE, SavingsStrategy.BALANCED);

            assertEquals(GoalResult.CANNOT_REACH_GOAL, report.result());
            assertEquals(
                    List.of(OptionType.LONGER_DEADLINE, OptionType.LOWER_GOAL),
                    report.options().stream().map(option -> option.type()).toList());
        }

        @Test
        void shouldNotBuildLongerDeadlineOptionWhenAvailableMoneyIsNotPositive() {
            SavingsPlanReport zero = calculate(
                    "12000", "2000", "4800", "4800", RevenueType.STABLE, SavingsStrategy.BALANCED);
            SavingsPlanReport belowZero = calculate(
                    "12000", "2000", "4000", "4800", RevenueType.STABLE, SavingsStrategy.BALANCED);

            assertEquals(0, zero.availablePerMonth().compareTo(BigDecimal.ZERO));
            assertTrue(belowZero.availablePerMonth().signum() < 0);
            assertFalse(zero.options().stream().map(option -> option.type()).toList()
                    .contains(OptionType.LONGER_DEADLINE));
            assertFalse(belowZero.options().stream().map(option -> option.type()).toList()
                    .contains(OptionType.LONGER_DEADLINE));
        }

        @Test
        void shouldUseDifferentRevenueWhenHistoryIsVariable() {
            List<SavingsPlanMonthDto> monthlyData = new ArrayList<>();
            for (int month = 0; month < 6; month++) {
                monthlyData.add(new SavingsPlanMonthDto(
                        YearMonth.of(2026, 5).plusMonths(month).atDay(1),
                        BigDecimal.valueOf((month + 1) * 1000L),
                        Map.of(ExpenseCategory.FOOD, new BigDecimal("2000"))));
            }

            SavingsPlanReport stable = calculate(monthlyData, RevenueType.STABLE);
            SavingsPlanReport variable = calculate(monthlyData, RevenueType.VARIABLE);

            assertEquals(0, stable.monthlyRevenue().compareTo(new BigDecimal("3500.00")));
            assertEquals(0, variable.monthlyRevenue().compareTo(new BigDecimal("2250.00")));
        }

        @Test
        void shouldApplyEachSavingsStrategyWhenCalculatingAvailableMoney() {
            SavingsPlanReport safe = calculate(
                    "12000", "2000", "6000", "4800", RevenueType.STABLE, SavingsStrategy.SAFE);
            SavingsPlanReport balanced = calculate(
                    "12000", "2000", "6000", "4800", RevenueType.STABLE, SavingsStrategy.BALANCED);
            SavingsPlanReport aggressive = calculate(
                    "12000", "2000", "6000", "4800", RevenueType.STABLE, SavingsStrategy.AGGRESSIVE);

            assertEquals(0, safe.availablePerMonth().compareTo(new BigDecimal("720.00")));
            assertEquals(0, balanced.availablePerMonth().compareTo(new BigDecimal("960.00")));
            assertEquals(0, aggressive.availablePerMonth().compareTo(new BigDecimal("1200.00")));
        }

        @Test
        void shouldScaleMonthlyNeedToDaysWhenTargetIsLessThanOneMonthAway() {
            SavingsPlanReport report = calculate(
                    "2124", "2000", "6000", "4800",
                    RevenueType.STABLE, SavingsStrategy.BALANCED, TODAY.plusDays(16));

            assertEquals(0, report.neededPerMonth().compareTo(new BigDecimal("232.50")));
            assertEquals(GoalResult.CAN_REACH_GOAL, report.result());
        }

        @Test
        void shouldCalculateMonthlyNeedWithoutDividingByZeroWhenTargetIsTomorrow() {
            SavingsPlanReport report = calculate(
                    "2124", "2000", "6000", "4800",
                    RevenueType.STABLE, SavingsStrategy.BALANCED, TODAY.plusDays(1));

            assertEquals(0, report.neededPerMonth().compareTo(new BigDecimal("3720.00")));
            assertEquals(GoalResult.CANNOT_REACH_GOAL, report.result());
        }

        @Test
        void shouldUseDayBasedNeedWhenTargetIsWithinSixtyDays() {
            SavingsPlanReport report = calculate(
                    "2124", "2000", "6000", "4800",
                    RevenueType.STABLE, SavingsStrategy.BALANCED, TODAY.plusDays(45));

            assertEquals(0, report.neededPerMonth().compareTo(new BigDecimal("82.67")));
        }

        @Test
        void shouldUseDayBasedNeedWhenTargetIsExactlySixtyDaysAway() {
            SavingsPlanReport report = calculate(
                    "2124", "2000", "6000", "4800",
                    RevenueType.STABLE, SavingsStrategy.BALANCED, TODAY.plusDays(60));

            assertEquals(0, report.neededPerMonth().compareTo(new BigDecimal("62.00")));
        }

        @Test
        void shouldUseMonthBasedNeedWhenTargetIsMoreThanSixtyDaysAway() {
            SavingsPlanReport report = calculate(
                    "2124", "2000", "6000", "4800",
                    RevenueType.STABLE, SavingsStrategy.BALANCED, TODAY.plusDays(61));

            assertEquals(0, report.neededPerMonth().compareTo(new BigDecimal("62.00")));
        }
    }

    private SavingsPlanReport calculate(
            String target,
            String savings,
            String revenue,
            String expenses,
            RevenueType revenueType,
            SavingsStrategy strategy) {
        return calculate(target, savings, revenue, expenses, revenueType, strategy, TODAY.plusMonths(8));
    }

    private SavingsPlanReport calculate(
            String target,
            String savings,
            String revenue,
            String expenses,
            RevenueType revenueType,
            SavingsStrategy strategy,
            LocalDate targetDate) {
        SavingsPlanRequest request = new SavingsPlanRequest(
                new BigDecimal(target), targetDate, new BigDecimal(savings), revenueType, strategy);
        List<SavingsPlanMonthDto> monthlyData = new ArrayList<>();
        for (int month = 0; month < 6; month++) {
            monthlyData.add(new SavingsPlanMonthDto(
                    YearMonth.of(2026, 5).plusMonths(month).atDay(1),
                    new BigDecimal(revenue),
                    Map.of(ExpenseCategory.FOOD, new BigDecimal(expenses))));
        }
        return calculator.calculate(request, monthlyData, TODAY);
    }

    private SavingsPlanReport calculate(List<SavingsPlanMonthDto> monthlyData, RevenueType revenueType) {
        SavingsPlanRequest request = new SavingsPlanRequest(
                new BigDecimal("12000"),
                TODAY.plusMonths(8),
                new BigDecimal("2000"),
                revenueType,
                SavingsStrategy.BALANCED);
        return calculator.calculate(request, monthlyData, TODAY);
    }
}
