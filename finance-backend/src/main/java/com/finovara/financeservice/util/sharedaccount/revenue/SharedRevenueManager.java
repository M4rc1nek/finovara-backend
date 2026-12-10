package com.finovara.financeservice.util.sharedaccount.revenue;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.sharedaccount.revenue.model.SharedRevenue;
import com.finovara.financeservice.sharedaccount.revenue.repository.SharedRevenueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SharedRevenueManager {
    private final SharedRevenueRepository sharedRevenueRepository;

    public SharedRevenue getByUserIdOrThrow(Long userId, Long revenueId) {
        return sharedRevenueRepository.findByIdAndOwnerIdOrMemberId(revenueId, userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Revenue not found"));
    }
}
