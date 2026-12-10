package com.finovara.financeservice.piggybank.service;

import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.user.datadeletable.UserDataDeletable;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.piggybank.dto.PiggyBankDto;
import com.finovara.financeservice.piggybank.mapper.PiggyBankMapper;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import com.finovara.financeservice.util.settings.recurring.RecurringSettingsManager;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import com.finovara.financeservice.util.transaction.piggybank.PiggyBankCalculator;
import com.finovara.financeservice.util.transaction.piggybank.PiggyBankCheckGoalCompletion;
import com.finovara.financeservice.util.transaction.piggybank.PiggyBankValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PiggyBankManagementService implements UserDataDeletable {

    @Value("${piggy-bank.max-piggy-banks}")
    private int maxPiggyBanks;

    private final PiggyBankRepository piggyBankRepository;
    private final RecurringSettingsRepository recurringSettingsRepository;
    private final PiggyBankManagerService piggyBankManagerService;
    private final RecurringSettingsManager recurringSettingsManager;
    private final PiggyBankMapper piggyBankMapper;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;
    private final PiggyBankManagementWriter piggyBankManagementWriter;

    public Long addPiggyBank(PiggyBankDto piggyBankDto, Long userId) {
        PiggyBankValidator.validateGoalAmount(piggyBankDto);
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(piggyBankDto.authorizationCode()));
        return piggyBankManagementWriter.addPiggyBank(piggyBankDto, userId, maxPiggyBanks);
    }

    public Long editPiggyBank(Long userId, PiggyBankDto piggyBankDto, Long piggyBankId) {
        PiggyBankValidator.validateGoalAmount(piggyBankDto);
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(piggyBankDto.authorizationCode()));
        return piggyBankManagementWriter.editPiggyBank(userId, piggyBankDto, piggyBankId);
    }

    @Transactional(readOnly = true)
    public List<PiggyBankDto> getAllPiggyBanks(Long userId) {
        return piggyBankManagerService.getPiggyBanksByUserId(userId).stream()
                .map(piggyBank -> piggyBankMapper.mapToPiggyBankDto(piggyBank, PiggyBankCalculator.calculateProgress(piggyBank),
                        PiggyBankCheckGoalCompletion.isGoalCompleted(piggyBank)))
                .toList();
    }

    public void deletePiggyBank(Long userId, Long piggyBankId, String authorizationCode) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        piggyBankManagementWriter.deletePiggyBank(userId, piggyBankId);
    }

    @Override
    @Transactional
    public void deleteByUserId(Long userId) {
        List<PiggyBank> piggyBanks = piggyBankRepository.findAllByUserIdIncludingDeleted(userId);
        List<Long> piggyBankIds = piggyBanks.stream().map(PiggyBank::getId).toList();
        List<RecurringSettings> settings =
                piggyBankIds.isEmpty() ? List.of() : recurringSettingsManager.getAllByPiggyBankIds(piggyBankIds);
        settings.forEach(setting -> {
            setting.setEnable(false);
            setting.setPiggyBankId(null);
            setting.setNextExecutionDate(null);
        });
        recurringSettingsRepository.saveAll(settings);
        piggyBankRepository.deleteAll(piggyBanks);
        log.info("Deleted piggyBank for userId={}", userId);
    }
}
