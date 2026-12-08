package com.finovara.financeservice.sharedaccount.wallet.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finovara.financeservice.sharedaccount.wallet.model.SharedWallet;
import com.finovara.financeservice.sharedaccount.wallet.repository.SharedWalletRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SharedWalletCreationWriterTest {

    private static final Long OWNER_ID = 1L;
    private static final Long MEMBER_ID = 2L;

    @Mock
    private SharedWalletRepository sharedWalletRepository;

    @InjectMocks
    private SharedWalletCreationWriter sharedWalletCreationWriter;

    @Nested
    class Create {

        @Test
        void shouldSaveWalletWithOwnerAndMemberWhenCreatingWallet() {
            ArgumentCaptor<SharedWallet> walletCaptor = ArgumentCaptor.forClass(SharedWallet.class);

            sharedWalletCreationWriter.create(OWNER_ID, MEMBER_ID);

            verify(sharedWalletRepository).save(walletCaptor.capture());
            assertEquals(OWNER_ID, walletCaptor.getValue().getOwnerId());
            assertEquals(MEMBER_ID, walletCaptor.getValue().getMemberId());
        }

        @Test
        void shouldReturnSavedWalletWhenCreatingWallet() {
            SharedWallet wallet = SharedWallet.create(OWNER_ID, MEMBER_ID);
            when(sharedWalletRepository.save(any(SharedWallet.class))).thenReturn(wallet);

            SharedWallet result = sharedWalletCreationWriter.create(OWNER_ID, MEMBER_ID);

            assertSame(wallet, result);
        }
    }
}
