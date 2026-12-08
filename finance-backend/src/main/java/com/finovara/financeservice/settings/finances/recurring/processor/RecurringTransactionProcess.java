package com.finovara.financeservice.settings.finances.recurring.processor;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class RecurringTransactionProcess {
    private static final int MAX_ITERATIONS = 100;

    private final RecurringOccurrenceWriter recurringOccurrenceWriter;

    public void processSingle(Long settingsId, LocalDate today) {
        int iterations = 0;
        while (iterations++ < MAX_ITERATIONS && recurringOccurrenceWriter.processNext(settingsId, today)) {
        }
        recurringOccurrenceWriter.finishBatch(settingsId);
    }
}