package com.finovara.financeservice.limit.service;

import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.mainaccount.activity.event.limit.LimitActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.LimitActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.limit.dto.LimitDto;
import com.finovara.financeservice.limit.model.Limit;
import com.finovara.financeservice.limit.repository.LimitRepository;
import com.finovara.financeservice.trash.service.TrashMoverService;
import com.finovara.financeservice.util.limit.manager.LimitManagerService;
import com.finovara.financeservice.util.limit.validator.LimitExpensesValidator;
import com.finovara.financeservice.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LimitManagementWriter {

    private final LimitRepository limitRepository;
    private final LimitManagerService limitManagerService;
    private final LimitExpensesValidator limitExpensesValidator;
    private final OutboxService outboxService;
    private final WalletService walletService;
    private final TrashMoverService trashMoverService;

    @Transactional
    public Long createLimit(LimitDto limitDto, Long userId) {
        walletService.lockWalletForUpdate(userId);
        limitExpensesValidator.validateCurrentExpensesDoNotExceedLimit(userId, limitDto);
        throwIfLimitAlreadyExists(userId, limitDto, null);

        Limit limit = Limit.builder()
                .periodType(limitDto.periodType())
                .category(limitDto.category())
                .amount(limitDto.amount())
                .isActive(true)
                .userId(userId)
                .build();

        Limit savedLimit = limitRepository.save(limit);
        outboxService.save("Limit", savedLimit.getId().toString(), "limit.changed",
                new LimitActivityEvent(userId, LimitActivityType.ADDED_LIMIT, savedLimit.getPeriodType().name(),
                        savedLimit.getAmount(), null, LocalDateTime.now()));
        return savedLimit.getId();
    }

    @Transactional
    public Long editLimit(LimitDto limitDto, Long limitId, Long userId) {
        walletService.lockWalletForUpdate(userId);
        Limit limit = limitManagerService.getLimitByUserIdOrThrow(userId, limitId);
        limitExpensesValidator.validateCurrentExpensesDoNotExceedLimit(userId, limitDto);
        throwIfLimitAlreadyExists(userId, limitDto, limitId);

        BigDecimal oldLimitAmount = limit.getAmount();
        limit.setPeriodType(limitDto.periodType());
        limit.setCategory(limitDto.category());
        limit.setAmount(limitDto.amount());

        outboxService.save("Limit", limitId.toString(), "limit.changed",
                new LimitActivityEvent(userId, LimitActivityType.EDITED_LIMIT, limit.getPeriodType().name(),
                        limit.getAmount(), oldLimitAmount, LocalDateTime.now()));
        return limitId;
    }

    @Transactional
    public void deleteLimit(Long userId, Long limitId) {
        walletService.lockWalletForUpdate(userId);
        Limit limit = limitManagerService.getLimitByUserIdOrThrow(userId, limitId);
        trashMoverService.moveLimitToTrash(limit, userId);
    }

    private void throwIfLimitAlreadyExists(Long userId, LimitDto limitDto, Long editedLimitId) {
        Optional<Limit> existing = limitDto.category() == null
                ? limitManagerService.findGeneralLimit(userId, limitDto.periodType())
                : limitManagerService.findCategoryLimit(userId, limitDto.periodType(), limitDto.category());
        if (existing.isPresent() && !existing.get().getId().equals(editedLimitId)) {
            throw new EntityAlreadyExistsException(limitDto.category() == null
                    ? "General limit already exists" : "Category limit already exists");
        }
    }
}
