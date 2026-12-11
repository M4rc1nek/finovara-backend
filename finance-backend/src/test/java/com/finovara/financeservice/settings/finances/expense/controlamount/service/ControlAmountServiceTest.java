package com.finovara.financeservice.settings.finances.expense.controlamount.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.settings.finances.expense.controlamount.dto.ControlAmountDto;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;

import com.finovara.financeservice.util.settings.SettingsManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ControlAmountServiceTest {

    @Mock
    private SettingsManager settingsManager;

    @Mock
    private AuthBackendClient authBackendClient;

    @Mock
    private AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Mock
    private ControlAmountWriter controlAmountWriter;

    @InjectMocks
    private ControlAmountService controlAmountService;

    private ExpenseSettings expenseSettings;

    private static final Long USER_ID = 1L;

    @BeforeEach
    void setUp() {
        expenseSettings = new ExpenseSettings();
    }

    @Nested
    class GetExpenseControlAmount {

        @BeforeEach
        void setUp() {
            when(settingsManager.getExpenseSettingsByUserId(USER_ID)).thenReturn(expenseSettings);
        }

        @Test
        void shouldReturnCorrectDtoWhenEnabled() {
            expenseSettings.setAmountThresholdEnabled(true);
            expenseSettings.setBlockedAmount(BigDecimal.valueOf(200));

            ControlAmountDto result = controlAmountService.getExpenseAmountControl(USER_ID);

            assertTrue(result.expenseAmountThresholdEnabled());
            assertEquals(BigDecimal.valueOf(200), result.blockedAmount());
        }

        @Test
        void shouldReturnCorrectDtoWhenDisabled() {
            expenseSettings.setAmountThresholdEnabled(false);
            expenseSettings.setBlockedAmount(BigDecimal.valueOf(50));

            ControlAmountDto result = controlAmountService.getExpenseAmountControl(USER_ID);

            assertFalse(result.expenseAmountThresholdEnabled());
            assertEquals(BigDecimal.valueOf(50), result.blockedAmount());
        }
    }

    @Nested
    class HandleExpenseControlAmount {

        @BeforeEach
        void setUp() {
            when(settingsManager.getExpenseSettingsByUserId(USER_ID)).thenReturn(expenseSettings);
        }


        @Test
        void shouldThrowExceptionWhenAmountExceedsLimit() {
            expenseSettings.setAmountThresholdEnabled(true);
            expenseSettings.setBlockedAmount(BigDecimal.valueOf(100));

            assertThrows(InvalidInputException.class,
                    () -> controlAmountService.handleExpenseAmountControl(USER_ID, BigDecimal.valueOf(150)));
        }

        @Test
        void shouldAllowExpenseWhenAmountEqualsControlAmount() {
            expenseSettings.setAmountThresholdEnabled(true);
            expenseSettings.setBlockedAmount(BigDecimal.valueOf(100));

            assertDoesNotThrow(() -> controlAmountService.handleExpenseAmountControl(USER_ID, BigDecimal.valueOf(100)));
        }

        @Test
        void shouldAllowWhenDisabled() {
            expenseSettings.setAmountThresholdEnabled(false);
            expenseSettings.setBlockedAmount(BigDecimal.valueOf(50));

            assertDoesNotThrow(() -> controlAmountService.handleExpenseAmountControl(USER_ID, BigDecimal.valueOf(1000)));
        }

        @Test
        void shouldTreatBlockedAmountAsZeroWhenBlockedAmountIsNull() {
            expenseSettings.setAmountThresholdEnabled(true);
            expenseSettings.setBlockedAmount(null);

            assertThrows(InvalidInputException.class,
                    () -> controlAmountService.handleExpenseAmountControl(USER_ID, BigDecimal.valueOf(10)));
        }
    }

    @Nested
    class SaveExpenseControlAmount {
        @Test
        void shouldEnableControlWhenRequested() {
            ControlAmountDto dto = new ControlAmountDto(true, BigDecimal.valueOf(100), null);

            controlAmountService.saveExpenseAmountControl(USER_ID, dto);

            verify(controlAmountWriter).save(USER_ID, true, BigDecimal.valueOf(100));
        }

        @Test
        void shouldDisableControlWhenRequested() {
            ControlAmountDto dto = new ControlAmountDto(false, BigDecimal.valueOf(50), null);

            controlAmountService.saveExpenseAmountControl(USER_ID, dto);

            verify(controlAmountWriter).save(USER_ID, false, BigDecimal.valueOf(50));
        }

        @Test
        void shouldSetZeroWhenNullAmount() {
            ControlAmountDto dto = new ControlAmountDto(true, null, null);

            controlAmountService.saveExpenseAmountControl(USER_ID, dto);

            verify(controlAmountWriter).save(USER_ID, true, BigDecimal.ZERO);
        }
    }
}
