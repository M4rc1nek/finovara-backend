package com.finovara.financeservice.sharedaccount.piggybank.service;

import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsResponse;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsService;
import com.finovara.financeservice.sharedaccount.piggybank.dto.SharedPiggyBankDto;
import com.finovara.financeservice.sharedaccount.piggybank.mapper.SharedPiggyBankMapper;
import com.finovara.financeservice.sharedaccount.piggybank.model.SharedPiggyBank;
import com.finovara.financeservice.sharedaccount.piggybank.repository.SharedPiggyBankRepository;
import com.finovara.financeservice.util.transaction.piggybank.PiggyBankCalculator;
import com.finovara.financeservice.util.transaction.piggybank.PiggyBankValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SharedPiggyBankManagementService {

    @Value("${piggy-bank.max-piggy-banks}")
    int maxPiggyBanks;

    private final SharedPiggyBankRepository sharedPiggyBankRepository;
    private final SharedPiggyBankMapper sharedPiggyBankMapper;
    private final SharedAccountParticipantsService sharedAccountParticipantsService;
    private final SharedPiggyBankManagementWriter sharedPiggyBankManagementWriter;

    public Long addPiggyBank(SharedPiggyBankDto dto, Long userId) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        PiggyBankValidator.validateSharedPiggyBankGoalAmount(dto);
        return sharedPiggyBankManagementWriter.addPiggyBank(dto, userId, maxPiggyBanks, participants);
    }

    public Long editPiggyBank(Long userId, SharedPiggyBankDto dto, Long piggyBankId) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        PiggyBankValidator.validateSharedPiggyBankGoalAmount(dto);
        return sharedPiggyBankManagementWriter.editPiggyBank(userId, dto, piggyBankId, participants);
    }

    public List<SharedPiggyBankDto> getAllPiggyBanks(Long userId) {
        return sharedPiggyBankRepository.findAllByUserId(userId).stream()
                .map(piggyBank -> sharedPiggyBankMapper.mapToPiggyBankDto(
                        piggyBank, PiggyBankCalculator.calculateSharedPiggyBankProgress(piggyBank)))
                .toList();
    }

    public void deletePiggyBank(Long userId, Long piggyBankId) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        sharedPiggyBankManagementWriter.deletePiggyBank(userId, piggyBankId, participants);
    }
}
