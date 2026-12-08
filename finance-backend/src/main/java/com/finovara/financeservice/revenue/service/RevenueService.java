package com.finovara.financeservice.revenue.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.user.datadeletable.UserDataDeletable;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.revenue.dto.RevenueDto;
import com.finovara.financeservice.revenue.mapper.RevenueMapper;
import com.finovara.financeservice.revenue.model.Revenue;
import com.finovara.financeservice.revenue.repository.RevenueRepository;
import com.finovara.financeservice.riskverification.service.RiskGuardService;
import com.finovara.financeservice.util.transaction.TransactionOrigin;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RevenueService implements UserDataDeletable {

    private final RevenueRepository revenueRepository;
    private final RevenueMapper revenueMapper;
    private final RevenueWriter revenueWriter;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;
    private final RiskGuardService riskGuardService;

    @Value("${finance.pagination.page-size}")
    private int pageSize;

    @CacheEvict(value = "revenue:suggestion", key = "#userId")
    public Long addRevenue(RevenueDto revenueDto, Long userId, HttpServletRequest servletRequest, TransactionOrigin origin) {
        validateAmount(revenueDto.amount());

        if (origin == TransactionOrigin.USER_MANUAL) {
            riskGuardService.guard(userId, RiskTriggerType.REVENUE, revenueDto.amount(), revenueDto.category().name(),
                    authBackendClient.getUserEmail(userId), revenueDto.riskVerificationSourceEventId(), servletRequest);
            authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(revenueDto.authorizationCode()));
        }

        Long revenueId = revenueWriter.addRevenue(revenueDto, userId);
        log.info("Created revenue revenueId={} userId={} origin={}", revenueId, userId, origin);
        return revenueId;
    }

    @CacheEvict(value = "revenue:suggestion", key = "#userId")
    public Long editRevenue(RevenueDto revenueDto, Long revenueId, Long userId, HttpServletRequest servletRequest) {
        validateAmount(revenueDto.amount());

        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(revenueDto.authorizationCode()));
        riskGuardService.guard(userId, RiskTriggerType.REVENUE, revenueDto.amount(), revenueDto.category().name(),
                authBackendClient.getUserEmail(userId), revenueDto.riskVerificationSourceEventId(), servletRequest);

        Long updatedRevenueId = revenueWriter.editRevenue(revenueDto, revenueId, userId);
        log.info("Updated revenue revenueId={} userId={}", updatedRevenueId, userId);
        return updatedRevenueId;
    }

    @Transactional(readOnly = true)
    public List<RevenueDto> getRevenue(Long userId, int page) {
        return revenueRepository.findAllByUserId(userId, PageRequest.of(page, pageSize)).stream()
                .map(revenueMapper::mapRevenueToDto)
                .toList();
    }

    @CacheEvict(value = "revenue:suggestion", key = "#userId")
    public void deleteRevenue(Long revenueId, Long userId, String authorizationCode) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));

        revenueWriter.deleteRevenue(revenueId, userId);
        log.info("Deleted revenue revenueId={} userId={}", revenueId, userId);
    }

    @Override
    @Transactional
    public void deleteByUserId(Long userId) {
        List<Revenue> revenues = revenueRepository.findAllByUserId(userId);
        revenueRepository.deleteAll(revenues);
        log.info("Deleted revenue for userId={}", userId);
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidInputException("Revenue amount must be positive");
        }
    }
}
