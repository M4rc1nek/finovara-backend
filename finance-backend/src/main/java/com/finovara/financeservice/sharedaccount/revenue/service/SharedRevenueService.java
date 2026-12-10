package com.finovara.financeservice.sharedaccount.revenue.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsResponse;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsService;
import com.finovara.financeservice.sharedaccount.revenue.dto.SharedRevenueDto;
import com.finovara.financeservice.sharedaccount.revenue.dto.SharedRevenueResponse;
import com.finovara.financeservice.sharedaccount.revenue.mapper.SharedRevenueMapper;
import com.finovara.financeservice.sharedaccount.revenue.model.SharedRevenue;
import com.finovara.financeservice.sharedaccount.revenue.repository.SharedRevenueRepository;
import com.finovara.financeservice.util.sharedaccount.revenue.SharedRevenueManager;
import com.finovara.financeservice.util.sharedaccount.SharedUsernameResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SharedRevenueService {

    private final SharedRevenueMapper sharedRevenueMapper;
    private final SharedRevenueRepository sharedRevenueRepository;
    private final SharedRevenueManager sharedRevenueManager;
    private final SharedAccountParticipantsService sharedAccountParticipantsService;
    private final SharedUsernameResolver usernameResolver;
    private final SharedRevenueWriter sharedRevenueWriter;

    @Value("${finance.pagination.page-size}")
    private int pageSize;

    public SharedRevenueResponse addSharedRevenue(SharedRevenueDto dto, Long userId) {
        validateAmount(dto.amount());
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        String createdByUsername = usernameResolver.resolve(List.of(userId)).get(userId);
        Long revenueId = sharedRevenueWriter.addSharedRevenue(dto, userId, participants, LocalDate.now());
        log.info("Created shared revenue revenueId={} userId={}", revenueId, userId);
        return new SharedRevenueResponse(revenueId, userId, createdByUsername);
    }

    public Long editRevenue(SharedRevenueDto dto, Long revenueId, Long userId) {
        validateAmount(dto.amount());
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        Long updatedRevenueId = sharedRevenueWriter.editRevenue(dto, revenueId, userId, participants);
        log.info("Updated shared revenue revenueId={} userId={}", updatedRevenueId, userId);
        return updatedRevenueId;
    }

    public List<SharedRevenueDto> getRevenue(Long userId, int page) {
        List<SharedRevenue> revenues = sharedRevenueRepository.findAllByOwnerIdOrMemberId(userId, PageRequest.of(page, pageSize));
        Map<Long, String> usernameById = usernameResolver.resolve(
                revenues.stream().map(SharedRevenue::getCreatedByUserId).collect(Collectors.toSet()));

        return revenues.stream()
                .map(revenue -> sharedRevenueMapper.mapToDto(revenue, usernameById.get(revenue.getCreatedByUserId())))
                .toList();
    }

    public void deleteRevenue(Long revenueId, Long userId) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        sharedRevenueWriter.deleteRevenue(revenueId, userId, participants);
        log.info("Deleted shared revenue revenueId={} userId={}", revenueId, userId);
    }

    public SharedRevenue getSharedRevenueByUserIdOrThrow(Long userId, Long revenueId) {
        return sharedRevenueManager.getByUserIdOrThrow(userId, revenueId);
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidInputException("Revenue amount must be positive");
        }
    }
}
