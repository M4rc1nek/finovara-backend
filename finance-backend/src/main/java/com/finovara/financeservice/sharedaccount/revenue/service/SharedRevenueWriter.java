package com.finovara.financeservice.sharedaccount.revenue.service;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.sharedaccount.SharedAccountActivityLogType;
import com.finovara.contracts.sharedaccount.event.activity.SharedAccountActivityLogEvent;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsResponse;
import com.finovara.financeservice.sharedaccount.revenue.dto.SharedRevenueDto;
import com.finovara.financeservice.sharedaccount.revenue.model.SharedRevenue;
import com.finovara.financeservice.sharedaccount.revenue.repository.SharedRevenueRepository;
import com.finovara.financeservice.util.sharedaccount.revenue.SharedRevenueManager;
import com.finovara.financeservice.sharedaccount.wallet.service.SharedWalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SharedRevenueWriter {

    private final SharedRevenueRepository sharedRevenueRepository;
    private final SharedRevenueManager sharedRevenueManager;
    private final SharedWalletService sharedWalletService;
    private final OutboxService outboxService;

    @Transactional
    public Long addSharedRevenue(SharedRevenueDto dto, Long userId, SharedAccountParticipantsResponse participants,
                                 LocalDate today) {
        sharedWalletService.addBalanceToWallet(userId, dto.amount());

        SharedRevenue saved = sharedRevenueRepository.save(SharedRevenue.builder()
                .amount(dto.amount())
                .category(dto.category())
                .createdAt(today)
                .description(dto.description())
                .ownerId(participants.ownerId())
                .memberId(participants.memberId())
                .createdByUserId(userId)
                .build());

        logActivity(participants, userId, saved.getId(), SharedAccountActivityLogType.REVENUE_CREATED);
        return saved.getId();
    }

    @Transactional
    public Long editRevenue(SharedRevenueDto dto, Long revenueId, Long userId, SharedAccountParticipantsResponse participants) {
        sharedWalletService.lockWalletForUpdate(userId);
        SharedRevenue existing = getSharedRevenueByUserIdOrThrow(userId, revenueId);
        applyWalletDelta(userId, existing.getAmount(), dto.amount());

        existing.setAmount(dto.amount());
        existing.setCategory(dto.category());
        existing.setDescription(dto.description());
        logActivity(participants, userId, revenueId, SharedAccountActivityLogType.REVENUE_EDITED);
        return revenueId;
    }

    @Transactional
    public void deleteRevenue(Long revenueId, Long userId, SharedAccountParticipantsResponse participants) {
        sharedWalletService.lockWalletForUpdate(userId);
        SharedRevenue revenue = getSharedRevenueByUserIdOrThrow(userId, revenueId);
        sharedWalletService.removeBalanceFromWallet(userId, revenue.getAmount());
        sharedRevenueRepository.delete(revenue);
        logActivity(participants, userId, revenueId, SharedAccountActivityLogType.REVENUE_DELETED);
    }

    private SharedRevenue getSharedRevenueByUserIdOrThrow(Long userId, Long revenueId) {
        return sharedRevenueManager.getByUserIdOrThrow(userId, revenueId);
    }

    private void applyWalletDelta(Long userId, BigDecimal oldAmount, BigDecimal newAmount) {
        BigDecimal delta = newAmount.subtract(oldAmount);
        if (delta.signum() > 0) {
            sharedWalletService.addBalanceToWallet(userId, delta);
        } else if (delta.signum() < 0) {
            sharedWalletService.removeBalanceFromWallet(userId, delta.negate());
        }
    }

    private void logActivity(SharedAccountParticipantsResponse participants, Long userId, Long revenueId,
                             SharedAccountActivityLogType type) {
        outboxService.save("SharedAccountRevenue", revenueId.toString(), "shared-account.activity",
                new SharedAccountActivityLogEvent(participants.ownerId(), participants.memberId(), userId, revenueId,
                        type, LocalDateTime.now()));
    }
}
