package com.finovara.securitymonitoring.riskchallenge.service;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.securitymonitoring.exception.conflict.RiskOperationStateException;
import com.finovara.securitymonitoring.riskchallenge.dto.ChallengeConfirmationResponse;
import com.finovara.securitymonitoring.riskengine.model.RiskOperation;
import com.finovara.securitymonitoring.riskengine.repository.RiskOperationRepository;
import com.finovara.securitymonitoring.util.riskoperation.RiskOperationManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class RiskChallengeWriter {

    private final RiskOperationRepository riskOperationRepository;
    private final RiskOperationManager riskOperationManager;

    @Transactional
    public void saveEmailCode(Long riskOperationId, String code, LocalDateTime expiresAt) {
        RiskOperation operation = findForUpdate(riskOperationId);
        operation.setEmailCode(code);
        operation.setEmailCodeExpiresAt(expiresAt);
        riskOperationRepository.save(operation);
    }

    @Transactional
    public ChallengeConfirmationResponse confirmPassword(Long riskOperationId) {
        RiskOperation operation = findForUpdate(riskOperationId);
        if (!operation.requiresPassword()) {
            throw new RiskOperationStateException("Risk operation id=" + riskOperationId + " does not require password confirmation");
        }

        operation.setPasswordConfirmed(true);
        riskOperationRepository.save(operation);
        return toConfirmationResponse(operation);
    }

    private RiskOperation findForUpdate(Long riskOperationId) {
        return riskOperationManager.getByIdForUpdateOrThrow(riskOperationId);
    }

    private ChallengeConfirmationResponse toConfirmationResponse(RiskOperation operation) {
        return new ChallengeConfirmationResponse(operation.getId(), operation.isFullyVerified());
    }
}
