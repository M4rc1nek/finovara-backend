package com.finovara.financeservice.piggybank.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankEditActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.PiggyBankActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.util.model.PiggyBankGoalType;
import com.finovara.financeservice.piggybank.dto.PiggyBankDto;
import com.finovara.financeservice.piggybank.goalplanner.service.GoalPlannerWriter;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import com.finovara.financeservice.trash.service.TrashMoverService;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import com.finovara.financeservice.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class PiggyBankManagementWriter {

    private final PiggyBankRepository piggyBankRepository;
    private final PiggyBankManagerService piggyBankManagerService;
    private final OutboxService outboxService;
    private final RecurringSettingsRepository recurringSettingsRepository;
    private final PiggyBankSettingsFactory piggyBankSettingsFactory;
    private final GoalPlannerWriter goalPlannerWriter;
    private final WalletService walletService;
    private final TrashMoverService trashMoverService;

    @Transactional
    public Long addPiggyBank(PiggyBankDto piggyBankDto, Long userId, int maxPiggyBanks) {
        walletService.lockWalletForUpdate(userId);

        List<String> existingNames = piggyBankRepository.findLowerCaseNamesByUserId(userId);
        if (existingNames.size() >= maxPiggyBanks) {
            throw new InvalidInputException("You have reached the maximum number of piggy banks: " + maxPiggyBanks);
        }
        if (existingNames.contains(piggyBankDto.name().toLowerCase(Locale.ROOT))) {
            throw new EntityAlreadyExistsException("This piggy bank name already exists");
        }

        PiggyBank saved = piggyBankRepository.save(PiggyBank.builder()
                .name(piggyBankDto.name())
                .amount(BigDecimal.ZERO)
                .createdAt(LocalDate.now())
                .userId(userId)
                .goalAmount(piggyBankDto.goalAmount())
                .goalType(piggyBankDto.goalType())
                .settings(piggyBankSettingsFactory.createDefaultPiggyBankSettings())
                .build());

        outboxService.save("PiggyBank", saved.getId().toString(), "piggybank.lifecycle.changed",
                new PiggyBankActivityEvent(userId, PiggyBankActivityType.ADDED_PIGGY_BANK, saved.getName(),
                        saved.getGoalType(), saved.getGoalAmount(), null, null, LocalDateTime.now()));

        log.info("Added a new Piggy Bank called {}, with a goal amount of {}",
                piggyBankDto.name(), piggyBankDto.goalAmount());
        return saved.getId();
    }

    @Transactional
    public Long editPiggyBank(Long userId, PiggyBankDto piggyBankDto, Long piggyBankId) {
        walletService.lockWalletForUpdate(userId);
        PiggyBank piggyBank = piggyBankManagerService.getPiggyBankForUpdateOrThrow(piggyBankId, userId);

        if (piggyBankRepository.existsByNameIgnoreCaseExcludingId(userId, piggyBankDto.name(), piggyBankId)) {
            throw new EntityAlreadyExistsException("This piggy bank name already exists");
        }

        String previousName = piggyBank.getName();
        PiggyBankGoalType previousGoalType = piggyBank.getGoalType();
        BigDecimal previousGoalAmount = piggyBank.getGoalAmount();

        piggyBank.setName(piggyBankDto.name());
        piggyBank.setGoalAmount(piggyBankDto.goalAmount());
        piggyBank.setGoalType(piggyBankDto.goalType());

        goalPlannerWriter.checkAndMarkGoalCompletion(piggyBank);
        outboxService.save("PiggyBank", piggyBankId.toString(), "piggybank.updated",
                new PiggyBankEditActivityEvent(userId, PiggyBankActivityType.EDITED_PIGGY_BANK,
                        piggyBank.getName(), previousName, piggyBank.getGoalType(), previousGoalType,
                        piggyBank.getGoalAmount(), previousGoalAmount, LocalDateTime.now()));

        log.info("Edited Piggy Bank. New name: {}, new goal amount: {}",
                piggyBankDto.name(), piggyBankDto.goalAmount());
        return piggyBankId;
    }

    @Transactional
    public void deletePiggyBank(Long userId, Long piggyBankId) {
        recurringSettingsRepository.findByUserIdAndPiggyBankIdForUpdate(userId, piggyBankId);
        walletService.lockWalletForUpdate(userId);

        PiggyBank piggyBank = piggyBankManagerService.getPiggyBankForUpdateOrThrow(piggyBankId, userId);

        if (piggyBank.getAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw new InvalidInputException("Cannot delete piggy bank with balance. Withdraw funds first.");
        }

        trashMoverService.movePiggyBankToTrash(piggyBank, userId);
        log.info("Manual deleted piggyBank for userId={}", userId);
    }
}
