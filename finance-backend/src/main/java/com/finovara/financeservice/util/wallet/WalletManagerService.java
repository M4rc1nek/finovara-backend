package com.finovara.financeservice.util.wallet;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class WalletManagerService {

    private final WalletRepository walletRepository;

    public Optional<Wallet> findWalletByUserId(Long userId) {
        return walletRepository.findByUserId(userId);
    }

    public Wallet getWalletByUserIdOrThrow(Long userId) {
        return walletRepository.findByUserId(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Wallet not found for this user"));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Wallet getWalletForUpdateOrThrow(Long userId) {
        return walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Wallet not found for this user"));
    }
}
