package com.finovara.activitylogservice.activitylog.mainaccount.revenue;

import com.finovara.activitylogservice.activitylog.mainaccount.revenue.dto.RevenueActivityDto;
import com.finovara.activitylogservice.activitylog.mainaccount.revenue.dto.RevenueActivityFilterDto;
import com.finovara.activitylogservice.activitylog.mainaccount.revenue.mapper.RevenueActivityMapper;
import com.finovara.activitylogservice.activitylog.mainaccount.revenue.model.RevenueActivity;
import com.finovara.activitylogservice.activitylog.mainaccount.revenue.repository.RevenueActivityRepository;
import com.finovara.activitylogservice.activitylog.mainaccount.revenue.service.RevenueActivityService;
import com.finovara.contracts.mainaccount.activity.event.revenue.RevenueActivityEvent;
import com.finovara.contracts.util.SortType;
import com.finovara.contracts.mainaccount.activity.model.RevenueActivityType;
import com.finovara.contracts.util.model.RevenueCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RevenueActivityServiceTest {

    private static final Long USER_ID = 1L;
    private static final LocalDateTime OCCURRED_AT = LocalDateTime.of(2026, 5, 25, 11, 0);

    @Mock
    private RevenueActivityRepository revenueActivityRepository;

    @Mock
    private RevenueActivityMapper revenueActivityMapper;

    @InjectMocks
    private RevenueActivityService revenueActivityService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(revenueActivityService, "pageSize", 10);
    }

    @Nested
    class FilterRevenueActivity {

        @Test
        void shouldReturnFilteredActivitiesWhenMatchingActivitiesExist() {
            RevenueActivityFilterDto filter = new RevenueActivityFilterDto(
                    RevenueActivityType.ADDED_REVENUE,
                    new BigDecimal("1000.00"),
                    new BigDecimal("900.00"),
                    RevenueCategory.SALARY,
                    RevenueCategory.BONUS,
                   LocalDate.of(2026, 5, 25)
            );
            RevenueActivity activity = RevenueActivity.builder().userId(USER_ID).build();
            RevenueActivityDto dto = new RevenueActivityDto(
                    RevenueActivityType.ADDED_REVENUE,
                    new BigDecimal("1000.00"),
                    new BigDecimal("900.00"),
                    RevenueCategory.SALARY,
                    RevenueCategory.BONUS,
                    OCCURRED_AT
            );

            when(revenueActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), any(Pageable.class)))
                    .thenReturn(List.of(activity));
            when(revenueActivityMapper.mapToRevenueActivity(activity)).thenReturn(dto);

            List<RevenueActivityDto> result = revenueActivityService.filterRevenueActivity(USER_ID, filter, 1);

            assertEquals(List.of(dto), result);
            verify(revenueActivityRepository).findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), any(Pageable.class));
        }

        @Test
        void shouldReturnEmptyListWhenNoActivitiesMatchFilter() {
            RevenueActivityFilterDto filter = new RevenueActivityFilterDto(null, null, null, null, null, null);
            when(revenueActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(null), any(Pageable.class))).thenReturn(List.of());

            List<RevenueActivityDto> result = revenueActivityService.filterRevenueActivity(USER_ID, filter, 0);

            assertTrue(result.isEmpty());
            verifyNoInteractions(revenueActivityMapper);
        }

        @Test
        void shouldThrowExceptionWhenFilterPageIsNegative() {
            RevenueActivityFilterDto filter = new RevenueActivityFilterDto(null, null, null, null, null, null);

            assertThrows(IllegalArgumentException.class, () -> revenueActivityService.filterRevenueActivity(USER_ID, filter, -1));
        }
    }

    @Nested
    class DeleteByUserId {

        @Test
        void shouldDeleteUserActivitiesWhenUserIdIsValid() {
            revenueActivityService.deleteByUserId(USER_ID);

            verify(revenueActivityRepository).findAllByUserId(USER_ID);
            verify(revenueActivityRepository).deleteAll(anyList());
        }
    }

    @Nested
    class HandleEvent {

        @Test
        void shouldSaveActivityWithEventValues() {
            RevenueActivityEvent event = new RevenueActivityEvent(
                    USER_ID,
                    RevenueActivityType.EDITED_REVENUE,
                    new BigDecimal("2000.00"),
                    RevenueCategory.BONUS,
                    new BigDecimal("1500.00"),
                    RevenueCategory.SALARY,
                    OCCURRED_AT
            );

            revenueActivityService.handleEvent(event);

            ArgumentCaptor<RevenueActivity> captor = ArgumentCaptor.forClass(RevenueActivity.class);
            verify(revenueActivityRepository).save(captor.capture());

            RevenueActivity activity = captor.getValue();
            assertEquals(USER_ID, activity.getUserId());
            assertEquals(event.type(), activity.getType());
            assertEquals(event.amount(), activity.getAmount());
            assertEquals(event.category(), activity.getCategory());
            assertEquals(event.previousAmount(), activity.getPreviousAmount());
            assertEquals(event.previousCategory(), activity.getPreviousCategory());
            assertEquals(OCCURRED_AT, activity.getCreatedAt());
        }
    }

    @Nested
    class GetRevenueActivity {

        @Test
        void shouldReturnMappedActivitiesWhenUserHasActivities() {
            RevenueActivity activity = RevenueActivity.builder().userId(USER_ID).build();
            RevenueActivityDto dto = new RevenueActivityDto(
                    RevenueActivityType.ADDED_REVENUE,
                    new BigDecimal("100.00"),
                    null,
                    RevenueCategory.SALARY,
                    null,
                    OCCURRED_AT
            );

            when(revenueActivityRepository.findByUserId(eq(USER_ID), any(Pageable.class))).thenReturn(List.of(activity));
            when(revenueActivityMapper.mapToRevenueActivity(activity)).thenReturn(dto);

            List<RevenueActivityDto> result = revenueActivityService.getRevenueActivity(USER_ID, SortType.NEWEST, 1);

            assertEquals(List.of(dto), result);
            verify(revenueActivityRepository).findByUserId(eq(USER_ID), any(Pageable.class));
            verify(revenueActivityMapper).mapToRevenueActivity(activity);
        }

        @Test
        void shouldReturnEmptyListWhenUserHasNoActivities() {
            when(revenueActivityRepository.findByUserId(eq(USER_ID), any(Pageable.class))).thenReturn(List.of());

            List<RevenueActivityDto> result = revenueActivityService.getRevenueActivity(USER_ID, SortType.OLDEST, 1);

            assertTrue(result.isEmpty());
            verifyNoInteractions(revenueActivityMapper);
        }

        @Test
        void shouldThrowExceptionWhenPageIsNegative() {
            assertThrows(IllegalArgumentException.class, () -> revenueActivityService.getRevenueActivity(USER_ID, SortType.NEWEST, -1));
        }
    }
}
