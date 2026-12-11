package com.finovara.financeservice.util.transaction.piggybank.manager;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PiggyBankManagerServiceTest {

    private static final Long PIGGY_BANK_ID = 1L;
    private static final Long USER_ID = 100L;

    @Mock
    private PiggyBankRepository piggyBankRepository;

    @InjectMocks
    private PiggyBankManagerService piggyBankManagerService;

    @Nested
    class FindPiggyBankByUserId {

        @Test
        void shouldReturnOptionalPiggyBankWhenRepositoryFindsIt() {
            PiggyBank piggyBank = new PiggyBank();
            when(piggyBankRepository.findByIdAndUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));

            Optional<PiggyBank> result = piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID);

            assertEquals(Optional.of(piggyBank), result);
            verify(piggyBankRepository).findByIdAndUserId(PIGGY_BANK_ID, USER_ID);
        }

        @Test
        void shouldReturnEmptyOptionalWhenPiggyBankDoesNotExist() {
            when(piggyBankRepository.findByIdAndUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.empty());

            Optional<PiggyBank> result = piggyBankManagerService.findPiggyBankByUserId(PIGGY_BANK_ID, USER_ID);

            assertEquals(Optional.empty(), result);
            verify(piggyBankRepository).findByIdAndUserId(PIGGY_BANK_ID, USER_ID);
        }
    }

    @Nested
    class GetPiggyBankByUserIdOrThrow {

        @Test
        void shouldReturnPiggyBankWhenRepositoryFindsIt() {
            PiggyBank piggyBank = new PiggyBank();
            when(piggyBankRepository.findByIdAndUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));

            PiggyBank result = piggyBankManagerService.getPiggyBankByUserIdOrThrow(PIGGY_BANK_ID, USER_ID);

            assertEquals(piggyBank, result);
            verify(piggyBankRepository).findByIdAndUserId(PIGGY_BANK_ID, USER_ID);
        }

        @Test
        void shouldThrowExceptionWhenPiggyBankDoesNotExist() {
            when(piggyBankRepository.findByIdAndUserId(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class,
                    () -> piggyBankManagerService.getPiggyBankByUserIdOrThrow(PIGGY_BANK_ID, USER_ID));

            verify(piggyBankRepository).findByIdAndUserId(PIGGY_BANK_ID, USER_ID);
        }
    }

    @Nested
    class CheckPiggyBankExistsOrThrow {

        @Test
        void shouldCompleteWithoutLoadingPiggyBankWhenItExists() {
            when(piggyBankRepository.existsByIdAndUserIdAndDeletedAtIsNull(PIGGY_BANK_ID, USER_ID)).thenReturn(true);

            piggyBankManagerService.checkPiggyBankExistsOrThrow(PIGGY_BANK_ID, USER_ID);

            verify(piggyBankRepository).existsByIdAndUserIdAndDeletedAtIsNull(PIGGY_BANK_ID, USER_ID);
        }

        @Test
        void shouldThrowExceptionWhenPiggyBankDoesNotExistForExistenceCheck() {
            when(piggyBankRepository.existsByIdAndUserIdAndDeletedAtIsNull(PIGGY_BANK_ID, USER_ID)).thenReturn(false);

            assertThrows(RequestedEntityNotFoundException.class,
                    () -> piggyBankManagerService.checkPiggyBankExistsOrThrow(PIGGY_BANK_ID, USER_ID));

            verify(piggyBankRepository).existsByIdAndUserIdAndDeletedAtIsNull(PIGGY_BANK_ID, USER_ID);
        }
    }

    @Nested
    class GetPiggyBankForUpdateOrThrow {

        @Test
        void shouldReturnLockedPiggyBankWhenRepositoryFindsIt() {
            PiggyBank piggyBank = new PiggyBank();
            when(piggyBankRepository.findByIdAndUserIdForUpdate(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.of(piggyBank));

            PiggyBank result = piggyBankManagerService.getPiggyBankForUpdateOrThrow(PIGGY_BANK_ID, USER_ID);

            assertEquals(piggyBank, result);
            verify(piggyBankRepository).findByIdAndUserIdForUpdate(PIGGY_BANK_ID, USER_ID);
        }

        @Test
        void shouldThrowExceptionWhenLockedPiggyBankDoesNotExist() {
            when(piggyBankRepository.findByIdAndUserIdForUpdate(PIGGY_BANK_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class,
                    () -> piggyBankManagerService.getPiggyBankForUpdateOrThrow(PIGGY_BANK_ID, USER_ID));

            verify(piggyBankRepository).findByIdAndUserIdForUpdate(PIGGY_BANK_ID, USER_ID);
        }
    }

    @Nested
    class GetPiggyBanksByUserId {

        @Test
        void shouldReturnPiggyBanksWhenUserOwnsThem() {
            List<PiggyBank> piggyBanks = List.of(new PiggyBank());
            when(piggyBankRepository.findAllByUserId(USER_ID)).thenReturn(piggyBanks);

            List<PiggyBank> result = piggyBankManagerService.getPiggyBanksByUserId(USER_ID);

            assertEquals(piggyBanks, result);
            verify(piggyBankRepository).findAllByUserId(USER_ID);
        }
    }

    @Nested
    class GetPiggyBanksByUserIdWithSettings {

        @Test
        void shouldReturnPiggyBanksWithSettingsWhenUserOwnsThem() {
            List<PiggyBank> piggyBanks = List.of(new PiggyBank());
            when(piggyBankRepository.findAllByUserIdWithSettings(USER_ID)).thenReturn(piggyBanks);

            List<PiggyBank> result = piggyBankManagerService.getPiggyBanksByUserIdWithSettings(USER_ID);

            assertEquals(piggyBanks, result);
            verify(piggyBankRepository).findAllByUserIdWithSettings(USER_ID);
        }
    }
}
