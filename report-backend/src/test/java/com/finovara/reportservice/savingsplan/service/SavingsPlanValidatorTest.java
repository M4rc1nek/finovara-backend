package com.finovara.reportservice.savingsplan.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.mainaccount.report.savingsplan.dto.SavingsPlanMonthDto;
import com.finovara.reportservice.savingsplan.dto.request.RevenueType;
import com.finovara.reportservice.savingsplan.dto.request.SavingsPlanRequest;
import com.finovara.reportservice.savingsplan.dto.request.SavingsStrategy;
import com.finovara.reportservice.savingsplan.service.validation.SavingsPlanValidator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SavingsPlanValidatorTest {

    private final SavingsPlanValidator validator = new SavingsPlanValidator();
    private final List<SavingsPlanMonthDto> monthlyData = List.of(
            new SavingsPlanMonthDto(LocalDate.of(2026, 1, 1), new BigDecimal("1000"), Map.of()));

    @Nested
    class Validate {

        @Test
        void shouldAcceptTargetDateOneDayInTheFutureWhenRevenueHistoryExists() {
            LocalDate today = LocalDate.of(2026, 1, 31);

            assertDoesNotThrow(() -> validator.validate(request(today.plusDays(1)), monthlyData, today));
        }

        @Test
        void shouldAcceptTargetDateInTheNextMonthWhenRevenueHistoryExists() {
            LocalDate today = LocalDate.of(2026, 3, 30);

            assertDoesNotThrow(() -> validator.validate(request(LocalDate.of(2026, 4, 30)), monthlyData, today));
        }

        @Test
        void shouldThrowExceptionWhenRequestIsNull() {
            LocalDate today = LocalDate.of(2026, 1, 31);

            InvalidInputException exception = assertThrows(
                    InvalidInputException.class,
                    () -> validator.validate(null, monthlyData, today));

            assertEquals("Dane planu oszczędzania są wymagane.", exception.getMessage());
        }

        @Test
        void shouldThrowExceptionWhenTargetDateIsNull() {
            LocalDate today = LocalDate.of(2026, 1, 31);
            SavingsPlanRequest request = new SavingsPlanRequest(
                    new BigDecimal("1000"), null, BigDecimal.ZERO,
                    RevenueType.STABLE, SavingsStrategy.BALANCED);

            InvalidInputException exception = assertThrows(
                    InvalidInputException.class,
                    () -> validator.validate(request, monthlyData, today));

            assertEquals("Termin osiągnięcia celu musi przypadać w przyszłości.", exception.getMessage());
        }

        @Test
        void shouldThrowExceptionWhenTargetDateIsToday() {
            LocalDate today = LocalDate.of(2026, 1, 31);

            InvalidInputException exception = assertThrows(
                    InvalidInputException.class,
                    () -> validator.validate(request(today), monthlyData, today));

            assertEquals("Termin osiągnięcia celu musi przypadać w przyszłości.", exception.getMessage());
        }

        @Test
        void shouldThrowExceptionWhenMonthlyDataIsNull() {
            LocalDate today = LocalDate.of(2026, 1, 31);

            InvalidInputException exception = assertThrows(
                    InvalidInputException.class,
                    () -> validator.validate(request(today.plusDays(1)), null, today));

            assertEquals("Nie znaleziono historii przychodów potrzebnej do utworzenia planu.", exception.getMessage());
        }

        @Test
        void shouldThrowExceptionWhenMonthlyDataIsEmpty() {
            LocalDate today = LocalDate.of(2026, 1, 31);

            InvalidInputException exception = assertThrows(
                    InvalidInputException.class,
                    () -> validator.validate(request(today.plusDays(1)), List.of(), today));

            assertEquals("Nie znaleziono historii przychodów potrzebnej do utworzenia planu.", exception.getMessage());
        }

        @Test
        void shouldThrowExceptionWhenRevenueHistoryHasNoPositiveRevenue() {
            LocalDate today = LocalDate.of(2026, 1, 31);
            List<SavingsPlanMonthDto> noPositiveRevenue = List.of(
                    new SavingsPlanMonthDto(LocalDate.of(2026, 1, 1), BigDecimal.ZERO, Map.of()),
                    new SavingsPlanMonthDto(LocalDate.of(2026, 2, 1), new BigDecimal("-100"), Map.of()));

            InvalidInputException exception = assertThrows(
                    InvalidInputException.class,
                    () -> validator.validate(request(today.plusDays(1)), noPositiveRevenue, today));

            assertEquals("Nie znaleziono historii przychodów potrzebnej do utworzenia planu.", exception.getMessage());
        }
    }

    private SavingsPlanRequest request(LocalDate targetDate) {
        return new SavingsPlanRequest(
                new BigDecimal("1000"),
                targetDate,
                BigDecimal.ZERO,
                RevenueType.STABLE,
                SavingsStrategy.BALANCED);
    }
}
