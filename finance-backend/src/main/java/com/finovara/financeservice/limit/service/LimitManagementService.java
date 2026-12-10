package com.finovara.financeservice.limit.service;

import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.user.datadeletable.UserDataDeletable;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.limit.dto.LimitDto;
import com.finovara.financeservice.limit.dto.LimitStatsDto;
import com.finovara.financeservice.limit.model.Limit;
import com.finovara.financeservice.limit.repository.LimitRepository;
import com.finovara.financeservice.util.limit.manager.LimitManagerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class LimitManagementService implements UserDataDeletable {
    private final LimitRepository limitRepository;
    private final LimitManagerService limitManagerService;
    private final LimitCalculateService limitCalculateService;
    private final LimitManagementWriter writer;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    public Long createLimit(LimitDto limitDto, Long userId) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(limitDto.authorizationCode()));
        Long limitId = writer.createLimit(limitDto, userId);
        log.info("Created limit limitId={} userId={}", limitId, userId);
        return limitId;
    }

    public Long editLimit(LimitDto limitDto, Long limitId, Long userId) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(limitDto.authorizationCode()));
        Long updatedLimitId = writer.editLimit(limitDto, limitId, userId);
        log.info("Updated limit limitId={} userId={}", updatedLimitId, userId);
        return updatedLimitId;
    }

    @Transactional(readOnly = true)
    public List<LimitStatsDto> getLimitStats(Long userId) {
        List<Limit> limits = limitManagerService.getActiveLimitsByUserId(userId);
        return limitCalculateService.calculateLimitStats(limits, LocalDate.now());
    }

    public void deleteLimit(Long userId, Long limitId, String authorizationCode) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        writer.deleteLimit(userId, limitId);
        log.info("Deleted limit limitId={} userId={}", limitId, userId);
    }

    @Override
    @Transactional
    public void deleteByUserId(Long userId) {
        List<Limit> limits = limitRepository.findAllByUserId(userId);
        limitRepository.deleteAll(limits);
        log.info("Deleted limit for userId={}", userId);
    }
}
