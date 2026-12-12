package com.finovara.reportservice.report.security.service;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.mainaccount.report.security.dto.SecurityReportDto;
import com.finovara.contracts.util.PeriodType;
import com.finovara.reportservice.feignclient.ActivityLogBackendClient;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SecurityReportServiceTest {

    private static final Long USER_ID = 1L;

    @Mock
    private ActivityLogBackendClient activityLogBackendClient;

    @Mock
    private SecurityReportDto report;

    @InjectMocks
    private SecurityReportService service;

    @Nested
    class BuildReport {

        @ParameterizedTest
        @EnumSource(PeriodType.class)
        void shouldReturnReportWhenPeriodTypeIsSupported(PeriodType periodType) {
            when(activityLogBackendClient.getSecurityReport(USER_ID, periodType)).thenReturn(report);

            SecurityReportDto result = service.buildReport(USER_ID, periodType);

            assertSame(report, result);
            verify(activityLogBackendClient).getSecurityReport(USER_ID, periodType);
        }

        @Test
        void shouldReturnNullWhenClientReturnsNull() {
            when(activityLogBackendClient.getSecurityReport(USER_ID, PeriodType.DAILY)).thenReturn(null);

            SecurityReportDto result = service.buildReport(USER_ID, PeriodType.DAILY);

            assertNull(result);
        }

        @Test
        void shouldPassNullUserIdToClientWhenUserIdIsNull() {
            when(activityLogBackendClient.getSecurityReport(null, PeriodType.MONTHLY)).thenReturn(report);

            SecurityReportDto result = service.buildReport(null, PeriodType.MONTHLY);

            assertSame(report, result);
            verify(activityLogBackendClient).getSecurityReport(null, PeriodType.MONTHLY);
        }

        @Test
        void shouldCallClientExactlyOnceWhenReportIsBuilt() {
            when(activityLogBackendClient.getSecurityReport(USER_ID, PeriodType.DAILY)).thenReturn(report);

            service.buildReport(USER_ID, PeriodType.DAILY);

            verify(activityLogBackendClient).getSecurityReport(USER_ID, PeriodType.DAILY);
            verifyNoMoreInteractions(activityLogBackendClient);
        }

        @Test
        void shouldThrowExceptionWhenPeriodTypeIsNull() {
            assertThrows(InvalidInputException.class, () -> service.buildReport(USER_ID, null));

            verifyNoInteractions(activityLogBackendClient);
        }

        @Test
        void shouldThrowExceptionWhenClientFails() {
            when(activityLogBackendClient.getSecurityReport(USER_ID, PeriodType.WEEKLY))
                    .thenThrow(new IllegalStateException("client error"));

            assertThrows(IllegalStateException.class, () -> service.buildReport(USER_ID, PeriodType.WEEKLY));

            verify(activityLogBackendClient).getSecurityReport(USER_ID, PeriodType.WEEKLY);
        }
    }
}
