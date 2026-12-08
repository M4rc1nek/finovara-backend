package com.finovara.financeservice.settings.finances.recurring.processor;

import com.finovara.contracts.mainaccount.transaction.event.transaction.RecurringExecutionSkippedEvent;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import com.finovara.financeservice.settings.finances.recurring.service.execution.RecurringExecutionContext;
import com.finovara.financeservice.settings.finances.recurring.service.execution.RecurringExecutionResult;
import com.finovara.financeservice.settings.finances.recurring.service.execution.RecurringExecutionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecurringOccurrenceWriter {

    private static final String SKIPPED_TOPIC = "notification.recurring-transaction-skipped";

    private final RecurringSettingsRepository recurringSettingsRepository;
    private final RecurringExecutionService recurringExecutionService;
    private final OutboxService outboxService;

    @Transactional
    public boolean processNext(Long settingsId, LocalDate today) {
        RecurringSettings settings = recurringSettingsRepository
                .findDueByIdForUpdateSkipLocked(settingsId, today)
                .orElse(null);
        if (settings == null || !isProcessable(settings)) {
            return false;
        }

        LocalDate scheduledDate = settings.getNextExecutionDate();
        LocalDate endDate = settings.getEndDate();
        if (!isWithinEndDate(scheduledDate, endDate)) {
            settings.setNextExecutionDate(null);
            return false;
        }

        RecurringExecutionContext context = recurringExecutionService.prepareContext(settings);
        RecurringExecutionResult result = recurringExecutionService.execute(settings, scheduledDate, context);

        if (result == RecurringExecutionResult.SKIPPED) {
            settings.setPendingSkippedCount(settings.getPendingSkippedCount() + 1);
            settings.setPendingLastSkippedDate(scheduledDate);
        } else if (settings.isEnable()) {
            settings.setSkippedNotificationSent(false);
        }

        if (!settings.isEnable()) {
            settings.setNextExecutionDate(null);
            return true;
        }

        LocalDate nextDate = settings.getPeriodType().addPeriod(scheduledDate);
        settings.setNextExecutionDate(isWithinEndDate(nextDate, endDate) ? nextDate : null);
        return true;
    }

    @Transactional
    public void finishBatch(Long settingsId) {
        RecurringSettings settings = recurringSettingsRepository.findByIdForUpdate(settingsId).orElse(null);
        if (settings == null) {
            return;
        }

        int skippedCount = settings.getPendingSkippedCount();
        if (skippedCount > 0 && !settings.isSkippedNotificationSent()) {
            outboxService.save("RecurringSettings", settings.getId().toString(), SKIPPED_TOPIC,
                    new RecurringExecutionSkippedEvent(settings.getUserId(), settings.getType(), settings.getId(),
                            settings.getAmount(), settings.getPendingLastSkippedDate(), skippedCount, LocalDateTime.now()));
            settings.setSkippedNotificationSent(true);
            log.info("Queued skipped recurring executions notification settingsId={} count={} lastSkippedDate={}",
                    settingsId, skippedCount, settings.getPendingLastSkippedDate());
        }

        settings.setPendingSkippedCount(0);
        settings.setPendingLastSkippedDate(null);
    }

    private boolean isProcessable(RecurringSettings settings) {
        return settings.isEnable() && settings.getType() != null && settings.getPeriodType() != null
                && settings.getAmount() != null && settings.getUserId() != null
                && settings.getNextExecutionDate() != null;
    }

    private boolean isWithinEndDate(LocalDate date, LocalDate endDate) {
        return endDate == null || !date.isAfter(endDate);
    }
}
