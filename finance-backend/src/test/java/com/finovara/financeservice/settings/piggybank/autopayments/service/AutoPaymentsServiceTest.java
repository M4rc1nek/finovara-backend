package com.finovara.financeservice.settings.piggybank.autopayments.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.piggybank.autopayments.dto.AutoPaymentsDto;
import com.finovara.financeservice.settings.piggybank.autopayments.model.PiggyBankAutomationMode;
import com.finovara.financeservice.settings.piggybank.completion.service.GoalCompletionService;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import com.finovara.financeservice.util.wallet.WalletManagerService;
import com.finovara.financeservice.wallet.model.Wallet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AutoPaymentsServiceTest {

    @Mock
    private PiggyBankManagerService piggyBankManagerService;
    @Mock
    private PiggyBankRepository piggyBankRepository;
    @Mock
    private WalletManagerService walletManagerService;
    @Mock
    private AutoPaymentsCore autoPaymentsCore;
    @Mock
    private GoalCompletionService goalCompletionService;

    @Mock
    private AuthBackendClient authBackendClient;

    @Mock
    private AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Mock
    private AutoPaymentsWriter autoPaymentsWriter;

    @InjectMocks
    private AutoPaymentsService autoPaymentsService;

    private final Long USER_ID = 1L;
    private final Long PIGGY_ID = 1L;

    private PiggyBank piggyBank;
    private Wallet wallet;

    @BeforeEach
    void setup() {
        wallet = Wallet.create(USER_ID);

        PiggyBankSettings settings = new PiggyBankSettings();
        piggyBank = new PiggyBank();
        piggyBank.setSettings(settings);
    }

    @Nested
    class CreateAndSaveAutoPayments {

        @Test
        void shouldActivateAutomationWhenPercentageIsProvided() {
            AutoPaymentsDto dto = new AutoPaymentsDto(true, BigDecimal.valueOf(20), null);

            autoPaymentsService.createAutomation(USER_ID, PIGGY_ID, dto);

            verify(autoPaymentsWriter).create(USER_ID, PIGGY_ID, dto);
        }

        @Test
        void shouldDeactivateAutomationWhenPercentageIsReset() {
            AutoPaymentsDto dto = new AutoPaymentsDto(false, BigDecimal.ZERO, null);

            autoPaymentsService.createAutomation(USER_ID, PIGGY_ID, dto);

            verify(autoPaymentsWriter).create(USER_ID, PIGGY_ID, dto);
        }

        @Test
        void shouldSaveDisabledAutomationWhenPercentageIsZero() {
            AutoPaymentsDto dto = new AutoPaymentsDto(false, BigDecimal.ZERO, null);

            autoPaymentsService.saveAutoPaymentsPiggyBank(USER_ID, PIGGY_ID, dto);

            verify(autoPaymentsWriter).save(USER_ID, PIGGY_ID, dto);
        }

        @Test
        void shouldSaveAutomationAndCreateActivityWhenAutomationIsEnabled() {
            AutoPaymentsDto dto = new AutoPaymentsDto(true, BigDecimal.TEN, null);

            autoPaymentsService.saveAutoPaymentsPiggyBank(USER_ID, PIGGY_ID, dto);

            verify(autoPaymentsWriter).save(USER_ID, PIGGY_ID, dto);
        }

        @Test
        void shouldCreateDisabledActivityWhenAutomationIsDisabled() {
            AutoPaymentsDto dto = new AutoPaymentsDto(false, null, null);

            autoPaymentsService.saveAutoPaymentsPiggyBank(USER_ID, PIGGY_ID, dto);

            verify(autoPaymentsWriter).save(USER_ID, PIGGY_ID, dto);
        }

        @Test
        void shouldThrowExceptionWhenActiveWithoutPercentage() {
            assertThrows(InvalidInputException.class, () -> autoPaymentsService.saveAutoPaymentsPiggyBank(USER_ID, PIGGY_ID, new AutoPaymentsDto(true, null, null)));
        }

        @Test
        void shouldThrowExceptionWhenAutomationActiveFlagIsMissing() {
            assertThrows(InvalidInputException.class, () -> autoPaymentsService.saveAutoPaymentsPiggyBank(
                    USER_ID, PIGGY_ID, new AutoPaymentsDto(null, BigDecimal.ZERO, null)));

            verifyNoInteractions(piggyBankManagerService, authBackendClient, additionalAuthorizationCodeResolver);
        }

        @ParameterizedTest
        @ValueSource(strings = {"0", "100.01"})
        void shouldThrowExceptionWhenPercentageIsOutsideAllowedRange(String percentage) {
            assertThrows(InvalidInputException.class, () -> autoPaymentsService.saveAutoPaymentsPiggyBank(
                    USER_ID, PIGGY_ID, new AutoPaymentsDto(true, new BigDecimal(percentage), "authorization-code")));

            verifyNoInteractions(piggyBankManagerService, authBackendClient, additionalAuthorizationCodeResolver);
        }
    }

    @Nested
    class GetAutoPayments {

        @Test
        void shouldReturnAutomationSettingsWhenPiggyBankExists() {
            PiggyBankSettings settings = new PiggyBankSettings();
            settings.setAutomationActive(true);
            settings.setAutomationPercentage(BigDecimal.valueOf(15));
            piggyBank.setSettings(settings);

            when(piggyBankManagerService.getPiggyBankByUserIdOrThrow(PIGGY_ID, USER_ID)).thenReturn(piggyBank);

            AutoPaymentsDto result = autoPaymentsService.getAutomation(USER_ID, PIGGY_ID);

            assertTrue(result.isAutomationActive());
            assertEquals(BigDecimal.valueOf(15), result.percentage());
        }

        @Test
        void shouldReturnZeroWhenInactive() {
            PiggyBankSettings settings = new PiggyBankSettings();
            settings.setAutomationActive(false);
            settings.setAutomationPercentage(BigDecimal.ZERO);
            piggyBank.setSettings(settings);

            when(piggyBankManagerService.getPiggyBankByUserIdOrThrow(PIGGY_ID, USER_ID)).thenReturn(piggyBank);

            AutoPaymentsDto result = autoPaymentsService.getAutomation(USER_ID, PIGGY_ID);

            assertFalse(result.isAutomationActive());
            assertEquals(BigDecimal.ZERO, result.percentage());
        }
    }

    @Nested
    class HandleAutoPayments {

        @Test
        void shouldDoNothingWhenNoPiggyBanks() {
            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(USER_ID)).thenReturn(Collections.emptyList());

            autoPaymentsService.handleRevenuePiggyBankAutomation(USER_ID, BigDecimal.TEN, PiggyBankAutomationMode.APPLY);

            verifyNoInteractions(autoPaymentsCore);
        }

        @ParameterizedTest
        @EnumSource(PiggyBankAutomationMode.class)
        void shouldProcessPiggyBankWhenAutomationIsActive(PiggyBankAutomationMode mode) {
            PiggyBankSettings settings = new PiggyBankSettings();
            settings.setAutomationActive(true);
            settings.setAutomationPercentage(BigDecimal.TEN);

            PiggyBank piggy = new PiggyBank();
            piggy.setSettings(settings);

            when(piggyBankManagerService.getPiggyBanksByUserIdWithSettings(USER_ID)).thenReturn(List.of(piggy));
            when(walletManagerService.getWalletForUpdateOrThrow(USER_ID)).thenReturn(wallet);

            autoPaymentsService.handleRevenuePiggyBankAutomation(USER_ID, BigDecimal.TEN, mode);

            verify(autoPaymentsCore).process(eq(USER_ID), eq(piggy), eq(wallet), any(), eq(mode));
            verify(goalCompletionService).handleGoalCompletion(USER_ID);
        }
    }
}
