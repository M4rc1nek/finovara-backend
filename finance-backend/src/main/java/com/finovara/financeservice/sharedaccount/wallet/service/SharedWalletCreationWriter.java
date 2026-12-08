package com.finovara.financeservice.sharedaccount.wallet.service;

import com.finovara.financeservice.sharedaccount.wallet.model.SharedWallet;
import com.finovara.financeservice.sharedaccount.wallet.repository.SharedWalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SharedWalletCreationWriter {

    private final SharedWalletRepository sharedWalletRepository;

    @Transactional
    public SharedWallet create(Long ownerId, Long memberId) {
        return sharedWalletRepository.save(SharedWallet.create(ownerId, memberId));
    }
}
