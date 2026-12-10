package com.finovara.financeservice.util.transaction.piggybank.manager;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PiggyBankManagerService {
    private final PiggyBankRepository piggyBankRepository;

    public Optional<PiggyBank> findPiggyBankByUserId(Long piggyBankId, Long userId) {
        return piggyBankRepository.findByIdAndUserId(piggyBankId, userId);
    }

    public PiggyBank getPiggyBankByUserIdOrThrow(Long piggyBankId, Long userId) {
        return piggyBankRepository.findByIdAndUserId(piggyBankId, userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Piggy Bank not found"));
    }

    public void checkPiggyBankExistsOrThrow(Long piggyBankId, Long userId) {
        if (!piggyBankRepository.existsByIdAndUserIdAndDeletedAtIsNull(piggyBankId, userId)) {
            throw new RequestedEntityNotFoundException("Piggy Bank not found");
        }
    }

    public PiggyBank getPiggyBankForUpdateOrThrow(Long piggyBankId, Long userId) {
        return piggyBankRepository.findByIdAndUserIdForUpdate(piggyBankId, userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Piggy bank not found"));
    }

    public List<PiggyBank> getPiggyBanksByUserId(Long userId) {
        return piggyBankRepository.findAllByUserId(userId);
    }

    public List<PiggyBank> getPiggyBanksByUserIdWithSettings(Long userId) {
        return piggyBankRepository.findAllByUserIdWithSettings(userId);
    }
}
