package com.finovara.notificationservice.notificationemail.service.digest.report.processor;

import com.finovara.contracts.user.authorization.dto.UserDataDto;
import com.finovara.contracts.mainaccount.report.digest.finance.PiggyBankSummaryDto;
import com.finovara.contracts.mainaccount.report.digest.finance.WeeklyFinanceDigestReportDto;
import com.finovara.notificationservice.feignclient.AuthBackendClient;
import com.finovara.notificationservice.feignclient.FinanceBackendClient;
import com.finovara.notificationservice.notificationemail.model.ScheduledEmailNotificationType;
import com.finovara.notificationservice.notificationemail.util.EmailNotifier;
import com.finovara.notificationservice.notificationemail.digest.report.finance.processor.WeeklyFinanceDigestReportEmailProcessor;
import com.finovara.notificationservice.notificationemail.util.CategoryLabelResolver;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WeeklyFinanceDigestReportEmailProcessorTest {

    private static final Long USER_ID = 1L;

    @Mock
    private AuthBackendClient authBackendClient;

    @Mock
    private FinanceBackendClient financeBackendClient;

    @Mock
    private EmailNotifier emailNotifier;

    @Mock
    private CategoryLabelResolver categoryLabelResolver;

    @InjectMocks
    private WeeklyFinanceDigestReportEmailProcessor processor;

    private WeeklyFinanceDigestReportDto fullReport() {
        return new WeeklyFinanceDigestReportDto(
                USER_ID,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 7),
                new BigDecimal("100.00"),
                null,
                new BigDecimal("200.00"),
                null,
                new BigDecimal("50.00"),
                new BigDecimal("30.00"),
                5,
                new BigDecimal("40.00"),
                null,
                LocalDate.of(2026, 1, 3),
                new BigDecimal("80.00"),
                null,
                LocalDate.of(2026, 1, 5),
                new PiggyBankSummaryDto(2, new BigDecimal("500.00"), new BigDecimal("75.00"), new BigDecimal("125.00"), true)
        );
    }

    private WeeklyFinanceDigestReportDto emptyReport() {
        return new WeeklyFinanceDigestReportDto(
                USER_ID,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                new PiggyBankSummaryDto(0, null, null, null, false)
        );
    }

    @Nested
    class SendWeeklyFinanceDigestEmail {

        @Test
        void shouldSendEmailWhenUserHasEmail() {
            WeeklyFinanceDigestReportDto report = fullReport();

            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of(report));
            when(authBackendClient.getUserSessions(List.of(USER_ID)))
                    .thenReturn(List.of(new UserDataDto(USER_ID, "john", "john@example.com", null)));
            when(categoryLabelResolver.resolveExpenseCategoryName(isNull())).thenReturn("Jedzenie");
            when(categoryLabelResolver.resolveRevenueCategoryName(isNull())).thenReturn("Wynagrodzenie");
            ArgumentCaptor<Map<String, String>> placeholdersCaptor = ArgumentCaptor.forClass(Map.class);

            processor.sendWeeklyFinanceDigestEmail();

            verify(emailNotifier).send(eq(ScheduledEmailNotificationType.WEEKLY_FINANCE_DIGEST_REPORT_EMAIL),
                    eq("john@example.com"), placeholdersCaptor.capture());
            assertEquals(Map.ofEntries(
                    Map.entry("username", "john"),
                    Map.entry("weekStart", "01.01.2026"),
                    Map.entry("weekEnd", "07.01.2026"),
                    Map.entry("expensesSum", "100.00"),
                    Map.entry("topExpenseCategory", "Jedzenie"),
                    Map.entry("revenuesSum", "200.00"),
                    Map.entry("topRevenueCategory", "Wynagrodzenie"),
                    Map.entry("remainingBudgetPercentage", "50.00"),
                    Map.entry("savedMoney", "30.00"),
                    Map.entry("daysWithoutExpense", "5"),
                    Map.entry("highestExpenseAmount", "40.00"),
                    Map.entry("highestExpenseCategory", "Jedzenie"),
                    Map.entry("highestExpenseDate", "03.01.2026"),
                    Map.entry("highestRevenueAmount", "80.00"),
                    Map.entry("highestRevenueCategory", "Wynagrodzenie"),
                    Map.entry("highestRevenueDate", "05.01.2026"),
                    Map.entry("piggyBankQuantity", "2"),
                    Map.entry("piggyBankTotalDeposited", "500.00"),
                    Map.entry("piggyBankProgressPercentage", "75.00"),
                    Map.entry("piggyBankRemainingAmount", "125.00"),
                    Map.entry("piggyBankGoalCompleted", "Tak")), placeholdersCaptor.getValue());
        }

        @Test
        void shouldNotSendEmailWhenUserEmailIsEmpty() {
            WeeklyFinanceDigestReportDto report = fullReport();

            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of(report));
            when(authBackendClient.getUserSessions(List.of(USER_ID)))
                    .thenReturn(List.of(new UserDataDto(USER_ID, "john", null, null)));

            processor.sendWeeklyFinanceDigestEmail();

            verify(emailNotifier, never()).send(any(), any(), any());
        }

        @Test
        void shouldNotCallAnythingWhenReportsListIsEmpty() {
            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of());

            processor.sendWeeklyFinanceDigestEmail();

            verifyNoInteractions(authBackendClient);
            verifyNoInteractions(emailNotifier);
        }

        @Test
        void shouldProcessMultipleReportsIndependently() {
            WeeklyFinanceDigestReportDto reportOne = fullReport();
            WeeklyFinanceDigestReportDto reportTwo = new WeeklyFinanceDigestReportDto(
                    2L, LocalDate.of(2026, 1, 8), LocalDate.of(2026, 1, 14),
                    new BigDecimal("10.00"), null, new BigDecimal("20.00"), null,
                    new BigDecimal("5.00"), new BigDecimal("3.00"), 1,
                    new BigDecimal("4.00"), null, LocalDate.of(2026, 1, 9),
                    new BigDecimal("8.00"), null, LocalDate.of(2026, 1, 10),
                    new PiggyBankSummaryDto(1, new BigDecimal("50.00"), new BigDecimal("10.00"), new BigDecimal("40.00"), false)
            );
            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of(reportOne, reportTwo));
            when(authBackendClient.getUserSessions(List.of(USER_ID, 2L))).thenReturn(List.of(
                    new UserDataDto(USER_ID, "john", "john@example.com", null),
                    new UserDataDto(2L, "anna", "anna@example.com", null)));
            when(categoryLabelResolver.resolveExpenseCategoryName(isNull())).thenReturn("Jedzenie");
            when(categoryLabelResolver.resolveRevenueCategoryName(isNull())).thenReturn("Wynagrodzenie");

            processor.sendWeeklyFinanceDigestEmail();

            verify(emailNotifier, times(2)).send(any(), any(), any());
            verify(authBackendClient).getUserSessions(List.of(USER_ID, 2L));
        }

        @Test
        void shouldUseDefaultUsernameWhenUsernameIsAbsent() {
            WeeklyFinanceDigestReportDto report = fullReport();

            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of(report));
            when(authBackendClient.getUserSessions(List.of(USER_ID)))
                    .thenReturn(List.of(new UserDataDto(USER_ID, null, "john@example.com", null)));
            when(categoryLabelResolver.resolveExpenseCategoryName(isNull())).thenReturn("Jedzenie");
            when(categoryLabelResolver.resolveRevenueCategoryName(isNull())).thenReturn("Wynagrodzenie");

            ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);

            processor.sendWeeklyFinanceDigestEmail();

            verify(emailNotifier).send(any(), any(), captor.capture());
            assertEquals("Użytkowniku", captor.getValue().get("username"));
        }

        @Test
        void shouldFormatNullValuesAsNotAvailable() {
            WeeklyFinanceDigestReportDto report = emptyReport();

            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of(report));
            when(authBackendClient.getUserSessions(List.of(USER_ID)))
                    .thenReturn(List.of(new UserDataDto(USER_ID, "john", "john@example.com", null)));
            when(categoryLabelResolver.resolveExpenseCategoryName(isNull())).thenReturn(null);
            when(categoryLabelResolver.resolveRevenueCategoryName(isNull())).thenReturn(null);

            ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);

            processor.sendWeeklyFinanceDigestEmail();

            verify(emailNotifier).send(any(), any(), captor.capture());
            assertEquals(Map.ofEntries(
                    Map.entry("username", "john"),
                    Map.entry("weekStart", "—"),
                    Map.entry("weekEnd", "—"),
                    Map.entry("expensesSum", "—"),
                    Map.entry("topExpenseCategory", "—"),
                    Map.entry("revenuesSum", "—"),
                    Map.entry("topRevenueCategory", "—"),
                    Map.entry("remainingBudgetPercentage", "—"),
                    Map.entry("savedMoney", "—"),
                    Map.entry("daysWithoutExpense", "—"),
                    Map.entry("highestExpenseAmount", "—"),
                    Map.entry("highestExpenseCategory", "—"),
                    Map.entry("highestExpenseDate", "—"),
                    Map.entry("highestRevenueAmount", "—"),
                    Map.entry("highestRevenueCategory", "—"),
                    Map.entry("highestRevenueDate", "—"),
                    Map.entry("piggyBankQuantity", "0"),
                    Map.entry("piggyBankTotalDeposited", "—"),
                    Map.entry("piggyBankProgressPercentage", "—"),
                    Map.entry("piggyBankRemainingAmount", "—"),
                    Map.entry("piggyBankGoalCompleted", "Nie")), captor.getValue());
        }

        @Test
        void shouldFormatGoalCompletedAsTakWhenTrue() {
            WeeklyFinanceDigestReportDto report = fullReport();

            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of(report));
            when(authBackendClient.getUserSessions(List.of(USER_ID)))
                    .thenReturn(List.of(new UserDataDto(USER_ID, "john", "john@example.com", null)));
            when(categoryLabelResolver.resolveExpenseCategoryName(isNull())).thenReturn("Jedzenie");
            when(categoryLabelResolver.resolveRevenueCategoryName(isNull())).thenReturn("Wynagrodzenie");

            ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);

            processor.sendWeeklyFinanceDigestEmail();

            verify(emailNotifier).send(any(), any(), captor.capture());
            assertEquals("Tak", captor.getValue().get("piggyBankGoalCompleted"));
        }

        @Test
        void shouldFormatDatesUsingDdMmYyyyPattern() {
            WeeklyFinanceDigestReportDto report = fullReport();

            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of(report));
            when(authBackendClient.getUserSessions(List.of(USER_ID)))
                    .thenReturn(List.of(new UserDataDto(USER_ID, "john", "john@example.com", null)));
            when(categoryLabelResolver.resolveExpenseCategoryName(isNull())).thenReturn("Jedzenie");
            when(categoryLabelResolver.resolveRevenueCategoryName(isNull())).thenReturn("Wynagrodzenie");

            ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);

            processor.sendWeeklyFinanceDigestEmail();

            verify(emailNotifier).send(any(), any(), captor.capture());
            assertEquals("01.01.2026", captor.getValue().get("weekStart"));
            assertEquals("07.01.2026", captor.getValue().get("weekEnd"));
        }

        @Test
        void shouldIncludePiggyBankQuantityAsPlainNumber() {
            WeeklyFinanceDigestReportDto report = fullReport();

            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of(report));
            when(authBackendClient.getUserSessions(List.of(USER_ID)))
                    .thenReturn(List.of(new UserDataDto(USER_ID, "john", "john@example.com", null)));
            when(categoryLabelResolver.resolveExpenseCategoryName(isNull())).thenReturn("Jedzenie");
            when(categoryLabelResolver.resolveRevenueCategoryName(isNull())).thenReturn("Wynagrodzenie");

            ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);

            processor.sendWeeklyFinanceDigestEmail();

            verify(emailNotifier).send(any(), any(), captor.capture());
            assertEquals("2", captor.getValue().get("piggyBankQuantity"));
        }

        @Test
        void shouldSkipReportWhenUserIsMissingFromUserSessions() {
            when(financeBackendClient.getWeeklyFinanceDigestReports()).thenReturn(List.of(fullReport()));
            when(authBackendClient.getUserSessions(List.of(USER_ID))).thenReturn(List.of());

            processor.sendWeeklyFinanceDigestEmail();

            verifyNoInteractions(emailNotifier, categoryLabelResolver);
        }
    }
}
