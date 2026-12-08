package com.finovara.financeservice.sharedaccount.piggybank.service;

import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsResponse;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsService;
import com.finovara.financeservice.util.transaction.piggybank.PiggyBankValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class SharedPiggyBankTransactionService {

    private final SharedAccountParticipantsService sharedAccountParticipantsService;
    private final SharedPiggyBankTransactionWriter sharedPiggyBankTransactionWriter;

    public BigDecimal addBalanceToPiggyBank(Long userId, Long piggyBankId, BigDecimal amount) {
        PiggyBankValidator.validateAmount(amount);
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        return sharedPiggyBankTransactionWriter.addBalanceToPiggyBank(userId, piggyBankId, amount, participants);
    }

    public BigDecimal removeBalanceFromPiggyBank(Long userId, Long piggyBankId, BigDecimal amount) {
        PiggyBankValidator.validateAmount(amount);
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        return sharedPiggyBankTransactionWriter.removeBalanceFromPiggyBank(userId, piggyBankId, amount, participants);
    }
}