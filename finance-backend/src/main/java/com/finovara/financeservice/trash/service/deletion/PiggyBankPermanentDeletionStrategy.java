package com.finovara.financeservice.trash.service.deletion;

import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.PiggyBankActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.exception.conflict.TrashItemsNoLongerExistException;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import com.finovara.financeservice.trash.model.TrashEntityType;
import com.finovara.financeservice.trash.model.TrashItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class PiggyBankPermanentDeletionStrategy implements TrashPermanentDeletionStrategy {

    private final PiggyBankRepository piggyBankRepository;
    private final RecurringSettingsRepository recurringSettingsRepository;
    private final OutboxService outboxService;

    @Override
    public boolean supports(TrashEntityType entityType) {
        return entityType == TrashEntityType.PIGGY_BANK;
    }

    @Override
    @Transactional(noRollbackFor = TrashItemsNoLongerExistException.class)
    public void delete(TrashItem item) {
        deleteAllPiggyBanks(List.of(item));
    }

    @Override
    @Transactional(noRollbackFor = TrashItemsNoLongerExistException.class)
    public void deleteAll(List<TrashItem> items) {
        deleteAllPiggyBanks(items);
    }

    private void deleteAllPiggyBanks(List<TrashItem> items) {
        List<Long> piggyBankIds = items.stream().map(TrashItem::getEntityId).toList();
        List<RecurringSettings> recurringSettings =
                recurringSettingsRepository.findAllByPiggyBankIdInForUpdate(piggyBankIds);
        List<PiggyBank> piggyBanks = piggyBankRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(piggyBankIds);
        List<Long> missingIds = TrashPermanentDeletionSupport.missingIds(
                piggyBankIds, piggyBanks.stream().map(PiggyBank::getId).toList());
        if (!missingIds.isEmpty()) {
            throw new TrashItemsNoLongerExistException(TrashEntityType.PIGGY_BANK.name(), missingIds);
        }

        piggyBankRepository.findAllByIdInWithSettingsAndGoalPlanner(piggyBankIds);
        piggyBanks.forEach(piggyBank -> outboxService.save("PiggyBank", piggyBank.getId().toString(),
                "trash.piggybank.activity", new PiggyBankActivityEvent(piggyBank.getUserId(),
                        PiggyBankActivityType.PERMANENTLY_DELETED, piggyBank.getName(), piggyBank.getGoalType(),
                        piggyBank.getGoalAmount(), null, null, LocalDateTime.now())));
        unlinkRecurringSettings(recurringSettings);
        recurringSettingsRepository.saveAll(recurringSettings);
        piggyBankRepository.deleteAll(piggyBanks);
    }

    private void unlinkRecurringSettings(List<RecurringSettings> settings) {
        settings.forEach(setting -> {
            setting.setEnable(false);
            setting.setPiggyBankId(null);
            setting.setNextExecutionDate(null);
        });
    }
}
