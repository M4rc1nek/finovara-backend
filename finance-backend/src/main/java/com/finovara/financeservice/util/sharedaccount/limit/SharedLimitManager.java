package com.finovara.financeservice.util.sharedaccount.limit;

import com.finovara.financeservice.sharedaccount.limit.model.SharedLimit;
import com.finovara.financeservice.sharedaccount.limit.repository.SharedLimitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SharedLimitManager {
    private final SharedLimitRepository sharedLimitRepository;

    public List<SharedLimit> getLimitsByUserId(Long userId) {
        return sharedLimitRepository.findAllByUserId(userId);
    }

}
