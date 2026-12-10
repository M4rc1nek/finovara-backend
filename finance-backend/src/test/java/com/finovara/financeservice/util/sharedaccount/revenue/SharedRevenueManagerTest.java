package com.finovara.financeservice.util.sharedaccount.revenue;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.sharedaccount.revenue.model.SharedRevenue;
import com.finovara.financeservice.sharedaccount.revenue.repository.SharedRevenueRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SharedRevenueManagerTest {

    private static final Long USER_ID = 10L;
    private static final Long REVENUE_ID = 20L;

    @Mock
    private SharedRevenueRepository sharedRevenueRepository;

    @Mock
    private SharedRevenue revenue;

    @InjectMocks
    private SharedRevenueManager manager;

    @Nested
    class GetByUserIdOrThrow {

        @Test
        void shouldReturnRevenueWhenItExists() {
            when(sharedRevenueRepository.findByIdAndOwnerIdOrMemberId(REVENUE_ID, USER_ID))
                    .thenReturn(Optional.of(revenue));

            SharedRevenue result = manager.getByUserIdOrThrow(USER_ID, REVENUE_ID);

            assertSame(revenue, result);
            verify(sharedRevenueRepository).findByIdAndOwnerIdOrMemberId(REVENUE_ID, USER_ID);
        }

        @Test
        void shouldThrowExceptionWhenRevenueDoesNotExist() {
            when(sharedRevenueRepository.findByIdAndOwnerIdOrMemberId(REVENUE_ID, USER_ID))
                    .thenReturn(Optional.empty());

            RequestedEntityNotFoundException exception = assertThrows(RequestedEntityNotFoundException.class,
                    () -> manager.getByUserIdOrThrow(USER_ID, REVENUE_ID));

            assertEquals("Revenue not found", exception.getMessage());
        }
    }
}
