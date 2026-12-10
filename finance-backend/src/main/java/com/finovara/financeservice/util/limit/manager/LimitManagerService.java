package com.finovara.financeservice.util.limit.manager;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.util.PeriodType;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.financeservice.limit.model.Limit;
import com.finovara.financeservice.limit.repository.LimitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LimitManagerService {
    private final LimitRepository limitRepository;

    public List<Limit> getActiveLimitsByUserId(Long userId) {
        return limitRepository.findAllActiveByUserId(userId);
    }

    public Limit getLimitByUserIdOrThrow(Long userId, Long limitId) {
        return limitRepository.findByIdAndUserId(userId, limitId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Active Limit not found"));
    }

    public Optional<Limit> findGeneralLimit(Long userId, PeriodType periodType) {
        return limitRepository.findGeneralLimit(userId, periodType);
    }

    public Optional<Limit> findCategoryLimit(Long userId, PeriodType periodType, ExpenseCategory category) {
        return limitRepository.findCategoryLimit(userId, periodType, category);
    }
}
