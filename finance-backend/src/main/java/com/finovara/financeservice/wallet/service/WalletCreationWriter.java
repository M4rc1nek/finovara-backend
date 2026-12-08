package com.finovara.financeservice.wallet.service;

import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WalletCreationWriter {

    private final WalletRepository walletRepository;

    @Transactional
    public Wallet create(Long userId) {
        return walletRepository.save(Wallet.create(userId));
    }
}
