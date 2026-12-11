package com.finovara.financeservice.settings.finances.expense.quantitylimit.service;

import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.exception.unprocessablecontent.MissingRequirementException;
import com.finovara.financeservice.exception.conflict.QuantityLimitOperationException;
import com.finovara.financeservice.expense.repository.ExpenseRepository;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.dto.CountQuantityLimitDto;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.validator.CountQuantityLimitValidator;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;
import com.finovara.financeservice.settings.finances.expense.repository.ExpenseSettingsRepository;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.contracts.util.PeriodType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.util.settings.SettingsManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Spy;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CountQuantityLimitServiceTest {

    @Mock
    private ExpenseSettingsRepository expenseSettingsRepository;

    @Mock
    private CountQuantityLimitValidator countQuantityLimitValidator;

    @Mock
    private SettingsManager settingsManager;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private AuthBackendClient authBackendClient;

    @Mock
    private OutboxService outboxService;

    @Mock
    private AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Spy
    @InjectMocks
    private CountQuantityLimitWriter countQuantityLimitWriter;

    @InjectMocks
    private CountQuantityLimitService countQuantityLimitService;

    private ExpenseSettings expenseSettings;

    private static final Long USER_ID = 1L;

    @BeforeEach
    void setup() {
        expenseSettings = new ExpenseSettings();
        when(settingsManager.getExpenseSettingsByUserId(USER_ID)).thenReturn(expenseSettings);
        countQuantityLimitService = new CountQuantityLimitService(
                settingsManager, expenseRepository, authBackendClient,
                countQuantityLimitValidator, additionalAuthorizationCodeResolver, countQuantityLimitWriter);
    }

    @Nested
    class SaveCountQuantityLimit {

        @Test
        void shouldEnableLimitWhenInputIsValid() {
            when(expenseRepository.countExpensesByUserIdAndCreatedAtBetween(anyLong(), any(), any())).thenReturn(2L);

            CountQuantityLimitDto dto = new CountQuantityLimitDto(true, PeriodType.DAILY, 5, null);

            countQuantityLimitService.saveCountQuantityLimit(USER_ID, dto);

            assertTrue(expenseSettings.isCountQuantityLimitEnabled());
            assertEquals(5, expenseSettings.getNumberOfQuantityLimit());

            ArgumentCaptor<SettingsActivityEvent> eventCaptor = ArgumentCaptor.forClass(SettingsActivityEvent.class);
            verify(outboxService).save(eq("User"), eq(USER_ID.toString()), eq("settings.changed"), eventCaptor.capture());
            assertEquals(SettingActivityStatus.ENABLED, eventCaptor.getValue().status());
        }
        @Test
        void shouldThrowExceptionWhenLimitIsExceeded() {
            when(expenseRepository.countExpensesByUserIdAndCreatedAtBetween(anyLong(), any(), any())).thenReturn(5L);

            CountQuantityLimitDto dto = new CountQuantityLimitDto(true, PeriodType.DAILY, 3, null);

            assertThrows(QuantityLimitOperationException.class, () -> countQuantityLimitService.saveCountQuantityLimit(USER_ID, dto));
        }

        @Test
        void shouldDisableLimitWhenLimitIsActive() {
            expenseSettings.setQuantityLimitEmergencyModeUsed(true);

            CountQuantityLimitDto dto = new CountQuantityLimitDto(false, PeriodType.DAILY, 5, null);

            countQuantityLimitService.saveCountQuantityLimit(USER_ID, dto);

            assertFalse(expenseSettings.isCountQuantityLimitEnabled());
            assertFalse(expenseSettings.isQuantityLimitEmergencyModeUsed());

            ArgumentCaptor<SettingsActivityEvent> eventCaptor = ArgumentCaptor.forClass(SettingsActivityEvent.class);
            verify(outboxService).save(eq("User"), eq(USER_ID.toString()), eq("settings.changed"), eventCaptor.capture());
            assertEquals(SettingActivityStatus.DISABLED, eventCaptor.getValue().status());
        }

    }
    @Nested
    class HandleExpenseLimit {
        @Test
        void shouldReturnTrueWhenPasswordWasVerifiedForExceededLimit() {
            expenseSettings.setCountQuantityLimitEnabled(true);
            expenseSettings.setQuantityLimitEmergencyModeEnabled(true);
            when(expenseRepository.countExpensesByUserIdAndCreatedAtBetween(eq(USER_ID), any(), any())).thenReturn(5L);

            CountQuantityLimitDto dto = new CountQuantityLimitDto(true, PeriodType.DAILY, 5, null);
            ConfirmPasswordDto confirmPasswordDto = new ConfirmPasswordDto("password");

            assertTrue(countQuantityLimitService.checkExpenseLimitExceeded(
                    USER_ID, dto, PeriodType.DAILY, confirmPasswordDto));
            verify(authBackendClient).verifyPassword(USER_ID, confirmPasswordDto);
        }

        @Test
        void shouldReturnFalseWhenLimitIsNotExceeded() {
            expenseSettings.setCountQuantityLimitEnabled(true);
            when(expenseRepository.countExpensesByUserIdAndCreatedAtBetween(eq(USER_ID), any(), any())).thenReturn(4L);

            CountQuantityLimitDto dto = new CountQuantityLimitDto(true, PeriodType.DAILY, 5, null);

            assertFalse(countQuantityLimitService.checkExpenseLimitExceeded(
                    USER_ID, dto, PeriodType.DAILY, null));
            verifyNoInteractions(authBackendClient);
        }

        @Test
        void shouldDoNothingWhenLimitDisabled() {
            expenseSettings.setCountQuantityLimitEnabled(false);

            countQuantityLimitService.handleExpenseLimitExceeded(USER_ID, new CountQuantityLimitDto(true,
                    PeriodType.DAILY, 5, null), PeriodType.DAILY, null);

            verifyNoInteractions(authBackendClient);
        }

        @Test
        void shouldUseEmergencyModeWhenPasswordProvided() {
            expenseSettings.setCountQuantityLimitEnabled(true);
            expenseSettings.setQuantityLimitEmergencyModeEnabled(true);

            when(expenseRepository.countExpensesByUserIdAndCreatedAtBetween(eq(USER_ID), any(), any())).thenReturn(5L);

            CountQuantityLimitDto dto = new CountQuantityLimitDto(true, PeriodType.DAILY, 5, null);
            ConfirmPasswordDto confirmPasswordDto = new ConfirmPasswordDto("password");

            countQuantityLimitService.handleExpenseLimitExceeded(USER_ID, dto, PeriodType.DAILY, confirmPasswordDto);

            verify(authBackendClient).verifyPassword(USER_ID, confirmPasswordDto);

            assertFalse(expenseSettings.isQuantityLimitEmergencyModeEnabled());
            assertTrue(expenseSettings.isQuantityLimitEmergencyModeUsed());
        }

        @Test
        void shouldRejectRaceWhenPasswordWasNotVerifiedBeforeLimitWasExceeded() {
            expenseSettings.setCountQuantityLimitEnabled(true);
            expenseSettings.setQuantityLimitEmergencyModeEnabled(true);
            when(expenseRepository.countExpensesByUserIdAndCreatedAtBetween(eq(USER_ID), any(), any())).thenReturn(5L);

            CountQuantityLimitDto dto = new CountQuantityLimitDto(true, PeriodType.DAILY, 5, null);
            ConfirmPasswordDto confirmPasswordDto = new ConfirmPasswordDto("password");

            assertThrows(MissingRequirementException.class,
                    () -> countQuantityLimitService.markExpenseLimitExceeded(
                            USER_ID, dto, PeriodType.DAILY, confirmPasswordDto, false));

            assertTrue(expenseSettings.isQuantityLimitEmergencyModeEnabled());
            assertFalse(expenseSettings.isQuantityLimitEmergencyModeUsed());
            verifyNoInteractions(authBackendClient);
        }

    }
    @Nested
    class GetCountQuantityLimit {
        @Test
        void shouldReturnEnabledLimitWhenLimitIsActive() {
            expenseSettings.setCountQuantityLimitEnabled(true);
            expenseSettings.setPeriodType(PeriodType.DAILY);
            expenseSettings.setNumberOfQuantityLimit(5);

            CountQuantityLimitDto dto = countQuantityLimitService.getCountQuantityLimit(USER_ID);

            assertTrue(dto.expenseCountLimitEnabled());
            assertEquals(PeriodType.DAILY, dto.periodType());
            assertEquals(5, dto.numberOfQuantityLimit());
        }

        @Test
        void shouldReturnDisabledLimitWhenLimitIsInactive() {
            expenseSettings.setCountQuantityLimitEnabled(false);
            expenseSettings.setPeriodType(PeriodType.WEEKLY);
            expenseSettings.setNumberOfQuantityLimit(10);

            CountQuantityLimitDto dto = countQuantityLimitService.getCountQuantityLimit(USER_ID);

            assertFalse(dto.expenseCountLimitEnabled());
            assertEquals(PeriodType.WEEKLY, dto.periodType());
            assertEquals(10, dto.numberOfQuantityLimit());
        }
    }
}
