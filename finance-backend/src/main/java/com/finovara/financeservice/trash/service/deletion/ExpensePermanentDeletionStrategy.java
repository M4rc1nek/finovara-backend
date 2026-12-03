package com.finovara.financeservice.trash.service.deletion;

import com.finovara.contracts.mainaccount.activity.event.expense.ExpenseActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.ExpenseActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.exception.conflict.TrashItemsNoLongerExistException;
import com.finovara.financeservice.expense.model.Expense;
import com.finovara.financeservice.expense.repository.ExpenseRepository;
import com.finovara.financeservice.trash.model.TrashEntityType;
import com.finovara.financeservice.trash.model.TrashItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class ExpensePermanentDeletionStrategy implements TrashPermanentDeletionStrategy {

    private final ExpenseRepository expenseRepository;
    private final OutboxService outboxService;

    @Override
    public boolean supports(TrashEntityType entityType) {
        return entityType == TrashEntityType.EXPENSE;
    }

    @Override
    @Transactional(noRollbackFor = TrashItemsNoLongerExistException.class)
    public void delete(TrashItem item) {
        deleteAllExpenses(List.of(item));
    }

    @Override
    @Transactional(noRollbackFor = TrashItemsNoLongerExistException.class)
    public void deleteAll(List<TrashItem> items) {
        deleteAllExpenses(items);
    }

    private void deleteAllExpenses(List<TrashItem> items) {
        List<Long> requestedIds = items.stream().map(TrashItem::getEntityId).toList();
        List<Expense> expenses = expenseRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(requestedIds);
        List<Long> missingIds = TrashPermanentDeletionSupport.missingIds(
                requestedIds, expenses.stream().map(Expense::getId).toList());
        if (!missingIds.isEmpty()) {
            throw new TrashItemsNoLongerExistException(TrashEntityType.EXPENSE.name(), missingIds);
        }
        expenses.forEach(expense -> outboxService.save("Expense", expense.getId().toString(),
                "trash.expense.activity", new ExpenseActivityEvent(expense.getUserId(),
                        ExpenseActivityType.PERMANENTLY_DELETED, expense.getAmount(), expense.getCategory(),
                        null, null, LocalDateTime.now())));
        expenseRepository.deleteAllInBatch(expenses);
    }

}
