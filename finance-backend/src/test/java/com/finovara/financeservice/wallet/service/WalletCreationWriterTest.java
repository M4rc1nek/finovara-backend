package com.finovara.financeservice.wallet.service;

import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WalletCreationWriterTest {

    @Mock
    private WalletRepository walletRepository;

    @InjectMocks
    private WalletCreationWriter writer;

    @Nested
    class Create {

        @Test
        void shouldPersistWalletWhenCreatingItForUser() {
            Wallet savedWallet = Wallet.create(10L);
            when(walletRepository.save(any(Wallet.class))).thenReturn(savedWallet);

            Wallet result = writer.create(10L);

            assertSame(savedWallet, result);
            verify(walletRepository).save(any(Wallet.class));
        }
    }
}
