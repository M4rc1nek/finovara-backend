package com.finovara.financeservice.settings.finances.expense.quantitylimit.service;

import com.finovara.financeservice.settings.finances.expense.quantitylimit.dto.CountQuantityLimitEmergencyModeDto;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;
import com.finovara.financeservice.util.settings.SettingsManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CountQuantityLimitEmergencyModeTest {

    @Mock
    private SettingsManager settingsManager;

    @InjectMocks
    private CountQuantityLimitEmergencyModeService emergencyModeService;

    private ExpenseSettings expenseSettings;

    private static final Long USER_ID = 1L;

    @BeforeEach
    void setup() {
        expenseSettings = new ExpenseSettings();
        when(settingsManager.getExpenseSettingsByUserId(USER_ID)).thenReturn(expenseSettings);
    }

    @ParameterizedTest
    @CsvSource({
            "true",
            "false"
    })
    void shouldSetEmergencyModeWhenDtoRequestsIt(boolean enabled) {
        CountQuantityLimitEmergencyModeDto dto =
                new CountQuantityLimitEmergencyModeDto(enabled);

        emergencyModeService.saveEmergencyMode(USER_ID, dto);

        assertEquals(enabled, expenseSettings.isQuantityLimitEmergencyModeEnabled());
    }
}
