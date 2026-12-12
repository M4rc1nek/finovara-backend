package com.finovara.reportservice.savingsplan.service;

import com.finovara.contracts.mainaccount.report.savingsplan.dto.SavingsPlanMonthDto;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.reportservice.feignclient.FinanceBackendReportClient;
import com.finovara.reportservice.savingsplan.dto.request.RevenueType;
import com.finovara.reportservice.savingsplan.dto.request.SavingsPlanRequest;
import com.finovara.reportservice.savingsplan.dto.request.SavingsStrategy;
import com.finovara.reportservice.savingsplan.dto.response.SavingsPlanReport;
import com.finovara.reportservice.savingsplan.service.calculation.SavingsPlanCalculator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavingsPlanServiceTest {

    @Mock
    private FinanceBackendReportClient financeBackendReportClient;

    @Mock
    private SavingsPlanCalculator savingsPlanCalculator;

    @InjectMocks
    private SavingsPlanService savingsPlanService;

    @Nested
    class CreateReport {

        @Test
        void shouldReturnCalculatedReportWhenUserDataIsLoaded() {
            LocalDate dateBeforeCreation = LocalDate.now();
            SavingsPlanRequest request = new SavingsPlanRequest(
                    new BigDecimal("1000"), dateBeforeCreation.plusMonths(2), BigDecimal.ZERO,
                    RevenueType.STABLE, SavingsStrategy.BALANCED);
            List<SavingsPlanMonthDto> data = List.of(new SavingsPlanMonthDto(
                    dateBeforeCreation.minusMonths(1), new BigDecimal("2000"),
                    Map.of(ExpenseCategory.FOOD, new BigDecimal("500"))));
            SavingsPlanReport expectedReport = new SavingsPlanReport(
                    null, null, null, null, null, null, null, null, null,
                    null, null, List.of(), List.of(), false, null);
            when(financeBackendReportClient.getSavingsPlanMonthlyData(42L)).thenReturn(data);
            when(savingsPlanCalculator.calculate(eq(request), eq(data), any(LocalDate.class)))
                    .thenReturn(expectedReport);

            SavingsPlanReport result = savingsPlanService.createReport(42L, request);
            LocalDate dateAfterCreation = LocalDate.now();

            verify(financeBackendReportClient).getSavingsPlanMonthlyData(42L);
            ArgumentCaptor<LocalDate> todayCaptor = ArgumentCaptor.forClass(LocalDate.class);
            verify(savingsPlanCalculator).calculate(eq(request), eq(data), todayCaptor.capture());
            assertFalse(todayCaptor.getValue().isBefore(dateBeforeCreation));
            assertFalse(todayCaptor.getValue().isAfter(dateAfterCreation));
            assertSame(expectedReport, result);
        }
    }
}
