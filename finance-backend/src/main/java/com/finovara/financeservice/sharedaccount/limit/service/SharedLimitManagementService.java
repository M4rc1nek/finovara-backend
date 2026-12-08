package com.finovara.financeservice.sharedaccount.limit.service;

import com.finovara.financeservice.sharedaccount.limit.dto.SharedLimitDto;
import com.finovara.financeservice.sharedaccount.limit.dto.SharedLimitStatsDto;
import com.finovara.financeservice.sharedaccount.limit.model.SharedLimit;
import com.finovara.financeservice.sharedaccount.limit.repository.SharedLimitRepository;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsResponse;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class SharedLimitManagementService {

    private final SharedLimitRepository sharedLimitRepository;
    private final SharedLimitCalculateService sharedLimitCalculateService;
    private final SharedAccountParticipantsService sharedAccountParticipantsService;
    private final SharedLimitManagementWriter sharedLimitManagementWriter;

    public Long createSharedLimit(SharedLimitDto limitDto, Long userId) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        Long limitId = sharedLimitManagementWriter.createSharedLimit(limitDto, userId, participants);
        log.info("Created shared limit limitId={} userId={}", limitId, userId);
        return limitId;
    }

    public Long editSharedLimit(SharedLimitDto limitDto, Long limitId, Long userId) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        Long updatedLimitId = sharedLimitManagementWriter.editSharedLimit(limitDto, limitId, userId, participants);
        log.info("Updated shared limit limitId={} userId={}", updatedLimitId, userId);
        return updatedLimitId;
    }

    @Transactional(readOnly = true)
    public List<SharedLimitStatsDto> getSharedLimitStats(Long userId) {
        List<SharedLimit> limits = sharedLimitRepository.findAllByUserId(userId);
        if (limits.isEmpty()) {
            return List.of();
        }
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        return sharedLimitCalculateService.calculateLimitStats(limits, participants, LocalDate.now());
    }

    public void deleteSharedLimit(Long userId, Long limitId) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        sharedLimitManagementWriter.deleteSharedLimit(userId, limitId, participants);
        log.info("Deleted shared limit limitId={} userId={}", limitId, userId);
    }
}
