package com.finovara.securitymonitoring.util.riskoperation;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.securitymonitoring.riskengine.model.RiskOperation;
import com.finovara.securitymonitoring.riskengine.repository.RiskOperationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RiskOperationManager {
    private final RiskOperationRepository riskOperationRepository;

    public RiskOperation getByIdForUpdateOrThrow(Long riskOperationId) {
        return riskOperationRepository.findByIdForUpdate(riskOperationId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Risk operation not found id=" + riskOperationId));
    }

}
