package com.finovara.financeservice.trash.service.deletion;

import com.finovara.contracts.mainaccount.activity.event.limit.LimitActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.LimitActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.exception.conflict.TrashItemsNoLongerExistException;
import com.finovara.financeservice.limit.model.Limit;
import com.finovara.financeservice.limit.repository.LimitRepository;
import com.finovara.financeservice.trash.model.TrashEntityType;
import com.finovara.financeservice.trash.model.TrashItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class LimitPermanentDeletionStrategy implements TrashPermanentDeletionStrategy {

    private final LimitRepository limitRepository;
    private final OutboxService outboxService;

    @Override
    public boolean supports(TrashEntityType entityType) {
        return entityType == TrashEntityType.LIMIT;
    }

    @Override
    @Transactional(noRollbackFor = TrashItemsNoLongerExistException.class)
    public void delete(TrashItem item) {
        deleteAllLimits(List.of(item));
    }

    @Override
    @Transactional(noRollbackFor = TrashItemsNoLongerExistException.class)
    public void deleteAll(List<TrashItem> items) {
        deleteAllLimits(items);
    }

    private void deleteAllLimits(List<TrashItem> items) {
        List<Long> requestedIds = items.stream().map(TrashItem::getEntityId).toList();
        List<Limit> limits = limitRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(requestedIds);
        List<Long> missingIds = TrashPermanentDeletionSupport.missingIds(
                requestedIds, limits.stream().map(Limit::getId).toList());
        if (!missingIds.isEmpty()) {
            throw new TrashItemsNoLongerExistException(TrashEntityType.LIMIT.name(), missingIds);
        }
        limits.forEach(limit -> outboxService.save("Limit", limit.getId().toString(),
                "trash.limit.activity", new LimitActivityEvent(limit.getUserId(),
                        LimitActivityType.PERMANENTLY_DELETED, limit.getPeriodType().name(),
                        limit.getAmount(), null, LocalDateTime.now())));
        limitRepository.deleteAllInBatch(limits);
    }

}
