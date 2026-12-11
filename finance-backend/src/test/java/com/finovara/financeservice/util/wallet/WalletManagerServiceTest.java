package com.finovara.financeservice.util.wallet;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.repository.WalletRepository;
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
class WalletManagerServiceTest {

    private static final Long USER_ID = 1L;

    @Mock
    private WalletRepository walletRepository;

    @InjectMocks
    private WalletManagerService walletManagerService;

    @Nested
    class FindWalletByUserId {

        @Test
        void shouldReturnOptionalWalletWhenItExists() {
            Wallet wallet = Wallet.create(USER_ID);
            when(walletRepository.findByUserId(USER_ID)).thenReturn(Optional.of(wallet));

            Optional<Wallet> result = walletManagerService.findWalletByUserId(USER_ID);

            assertEquals(Optional.of(wallet), result);
            verify(walletRepository).findByUserId(USER_ID);
        }

        @Test
        void shouldReturnEmptyOptionalWhenWalletDoesNotExist() {
            when(walletRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

            Optional<Wallet> result = walletManagerService.findWalletByUserId(USER_ID);

            assertEquals(Optional.empty(), result);
            verify(walletRepository).findByUserId(USER_ID);
        }
    }

    @Nested
    class GetWalletByUserIdOrThrow {

        @Test
        void shouldReturnWalletWhenItExists() {
            Wallet wallet = Wallet.create(USER_ID);
            when(walletRepository.findByUserId(USER_ID)).thenReturn(Optional.of(wallet));

            Wallet result = walletManagerService.getWalletByUserIdOrThrow(USER_ID);

            assertEquals(wallet, result);
            verify(walletRepository).findByUserId(USER_ID);
        }

        @Test
        void shouldThrowExceptionWhenWalletDoesNotExist() {
            when(walletRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class, () -> walletManagerService.getWalletByUserIdOrThrow(USER_ID));

            verify(walletRepository).findByUserId(USER_ID);
        }
    }

    @Nested
    class GetWalletForUpdateOrThrow {

        @Test
        void shouldReturnLockedWalletWhenItExists() {
            Wallet wallet = Wallet.create(USER_ID);
            when(walletRepository.findByUserIdForUpdate(USER_ID)).thenReturn(Optional.of(wallet));

            Wallet result = walletManagerService.getWalletForUpdateOrThrow(USER_ID);

            assertEquals(wallet, result);
            verify(walletRepository).findByUserIdForUpdate(USER_ID);
        }

        @Test
        void shouldThrowExceptionWhenLockedWalletDoesNotExist() {
            when(walletRepository.findByUserIdForUpdate(USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class, () -> walletManagerService.getWalletForUpdateOrThrow(USER_ID));

            verify(walletRepository).findByUserIdForUpdate(USER_ID);
        }
    }
}
