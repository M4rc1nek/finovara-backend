package com.finovara.financeservice.util.sharedaccount.limit;

import com.finovara.financeservice.sharedaccount.limit.model.SharedLimit;
import com.finovara.financeservice.sharedaccount.limit.repository.SharedLimitRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SharedLimitManagerTest {

    private static final Long USER_ID = 10L;

    @Mock
    private SharedLimitRepository sharedLimitRepository;

    @Mock
    private SharedLimit limit;

    @InjectMocks
    private SharedLimitManager manager;

    @Nested
    class GetLimitsByUserId {

        @Test
        void shouldReturnLimitsWhenUserOwnsLimits() {
            when(sharedLimitRepository.findAllByUserId(USER_ID)).thenReturn(List.of(limit));

            List<SharedLimit> result = manager.getLimitsByUserId(USER_ID);

            assertSame(limit, result.get(0));
            verify(sharedLimitRepository).findAllByUserId(USER_ID);
        }
    }
}
