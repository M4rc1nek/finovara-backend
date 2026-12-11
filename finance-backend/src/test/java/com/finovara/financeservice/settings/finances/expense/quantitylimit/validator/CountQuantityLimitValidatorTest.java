package com.finovara.financeservice.settings.finances.expense.quantitylimit.validator;

import com.finovara.contracts.exception.unprocessablecontent.MissingRequirementException;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.financeservice.exception.conflict.QuantityLimitOperationException;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CountQuantityLimitValidatorTest {
    private CountQuantityLimitValidator countQuantityLimitValidator;
    private ExpenseSettings expenseSettings;

    @BeforeEach
    void setUp() {
        expenseSettings = new ExpenseSettings();
        countQuantityLimitValidator = new CountQuantityLimitValidator();
    }

    @Nested
    class ValidateEmergencyMode {

        @Test
        void shouldThrowExceptionWhenEmergencyModeIsDisabled() {
            expenseSettings.setQuantityLimitEmergencyModeUsed(false);
            expenseSettings.setQuantityLimitEmergencyModeEnabled(false);

            assertThrows(QuantityLimitOperationException.class,
                    () -> countQuantityLimitValidator.validateEmergencyMode(5L, new ConfirmPasswordDto("password"), expenseSettings));
        }

        @ParameterizedTest
        @CsvSource({
                "true, true",
                "true, false"
        })
        void shouldThrowExceptionWhenEmergencyModeWasAlreadyUsed(boolean emergencyModeUsed, boolean emergencyModeEnabled) {
            expenseSettings.setQuantityLimitEmergencyModeUsed(emergencyModeUsed);
            expenseSettings.setQuantityLimitEmergencyModeEnabled(emergencyModeEnabled);

            assertThrows(QuantityLimitOperationException.class,
                    () -> countQuantityLimitValidator.validateEmergencyMode(5L, new ConfirmPasswordDto("password"), expenseSettings));
        }

        @Test
        void shouldThrowExceptionWhenEmergencyModeIsEnabledWithoutPassword() {
            expenseSettings.setQuantityLimitEmergencyModeUsed(false);
            expenseSettings.setQuantityLimitEmergencyModeEnabled(true);

            assertThrows(MissingRequirementException.class, () -> countQuantityLimitValidator.validateEmergencyMode(5L, null, expenseSettings));
        }

        @Test
        void shouldNotThrowExceptionWhenEmergencyModeIsEnabledAndPasswordIsConfirmed() {
            expenseSettings.setQuantityLimitEmergencyModeUsed(false);
            expenseSettings.setQuantityLimitEmergencyModeEnabled(true);

            assertDoesNotThrow(() -> countQuantityLimitValidator.validateEmergencyMode(
                    5L, new ConfirmPasswordDto("password"), expenseSettings));
        }
    }
}