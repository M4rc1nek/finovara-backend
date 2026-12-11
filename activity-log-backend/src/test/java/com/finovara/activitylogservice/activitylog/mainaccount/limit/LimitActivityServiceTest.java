package com.finovara.activitylogservice.activitylog.mainaccount.limit;

import com.finovara.activitylogservice.activitylog.mainaccount.limit.dto.LimitActivityDto;
import com.finovara.activitylogservice.activitylog.mainaccount.limit.dto.LimitActivityFilterDto;
import com.finovara.activitylogservice.activitylog.mainaccount.limit.mapper.LimitActivityMapper;
import com.finovara.activitylogservice.activitylog.mainaccount.limit.model.LimitActivity;
import com.finovara.activitylogservice.activitylog.mainaccount.limit.repository.LimitActivityRepository;
import com.finovara.activitylogservice.activitylog.mainaccount.limit.service.LimitActivityService;
import com.finovara.contracts.mainaccount.activity.event.limit.LimitActivityEvent;
import com.finovara.contracts.util.PeriodType;
import com.finovara.contracts.util.SortType;
import com.finovara.contracts.mainaccount.activity.model.LimitActivityType;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LimitActivityServiceTest {

    private static final Long USER_ID = 1L;
    private static final LocalDateTime OCCURRED_AT = LocalDateTime.of(2026, 5, 25, 12, 0);

    @Mock
    private LimitActivityRepository limitActivityRepository;

    @Mock
    private LimitActivityMapper limitActivityMapper;

    @InjectMocks
    private LimitActivityService limitActivityService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(limitActivityService, "pageSize", 10);
    }

    @Nested
    class FilterLimitActivity {

        @Test
        void shouldReturnFilteredActivitiesWhenMatchingActivitiesExist() {
            LimitActivityFilterDto filter = new LimitActivityFilterDto(
                    LimitActivityType.ADDED_LIMIT,
                    PeriodType.MONTHLY,
                    new BigDecimal("2500.00"),
                    new BigDecimal("2400.00"),
                    LocalDate.of(2026, 5, 25)
            );
            LimitActivity activity = LimitActivity.builder().userId(USER_ID).build();
            LimitActivityDto dto = new LimitActivityDto(
                    LimitActivityType.ADDED_LIMIT,
                    PeriodType.MONTHLY,
                    new BigDecimal("2500.00"),
                    new BigDecimal("2400.00"),
                    OCCURRED_AT
            );

            when(limitActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), any(Pageable.class)))
                    .thenReturn(List.of(activity));
            when(limitActivityMapper.mapToLimitActivity(activity)).thenReturn(dto);

            List<LimitActivityDto> result = limitActivityService.filterLimitActivity(USER_ID, filter, 1);

            assertEquals(List.of(dto), result);
            verify(limitActivityRepository).findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), any(Pageable.class));
        }

        @Test
        void shouldReturnEmptyListWhenNoActivitiesMatchFilter() {
            LimitActivityFilterDto filter = new LimitActivityFilterDto(null, null, null, null, null);
            when(limitActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(null), any(Pageable.class))).thenReturn(List.of());

            List<LimitActivityDto> result = limitActivityService.filterLimitActivity(USER_ID, filter, 0);

            assertTrue(result.isEmpty());
            verifyNoInteractions(limitActivityMapper);
        }

        @Test
        void shouldThrowExceptionWhenFilterPageIsNegative() {
            LimitActivityFilterDto filter = new LimitActivityFilterDto(null, null, null, null, null);

            assertThrows(IllegalArgumentException.class, () -> limitActivityService.filterLimitActivity(USER_ID, filter, -1));
        }
    }

    @Nested
    class DeleteByUserId {

        @Test
        void shouldDeleteUserActivitiesWhenUserIdIsValid() {
            limitActivityService.deleteByUserId(USER_ID);

            verify(limitActivityRepository).findAllByUserId(USER_ID);
            verify(limitActivityRepository).deleteAll(anyList());
        }
    }

    @Nested
    class HandleEvent {

        @Test
        void shouldSaveActivityWithEventValues() {
            LimitActivityEvent event = new LimitActivityEvent(
                    USER_ID,
                    LimitActivityType.EDITED_LIMIT,
                    PeriodType.MONTHLY.name(),
                    new BigDecimal("1000.00"),
                    new BigDecimal("800.00"),
                    OCCURRED_AT
            );

            limitActivityService.handleEvent(event);

            ArgumentCaptor<LimitActivity> captor = ArgumentCaptor.forClass(LimitActivity.class);
            verify(limitActivityRepository).save(captor.capture());

            LimitActivity activity = captor.getValue();
            assertEquals(USER_ID, activity.getUserId());
            assertEquals(event.type(), activity.getLimitActivityType());
            assertEquals(PeriodType.MONTHLY, activity.getPeriodType());
            assertEquals(event.amount(), activity.getAmount());
            assertEquals(event.previousAmount(), activity.getPreviousAmount());
            assertEquals(OCCURRED_AT, activity.getCreatedAt());
        }

        @Test
        void shouldSaveActivityWithNullPeriodWhenEventPeriodIsNull() {
            LimitActivityEvent event = new LimitActivityEvent(USER_ID, LimitActivityType.ADDED_LIMIT, null,
                    new BigDecimal("1000.00"), null, OCCURRED_AT);

            limitActivityService.handleEvent(event);

            ArgumentCaptor<LimitActivity> captor = ArgumentCaptor.forClass(LimitActivity.class);
            verify(limitActivityRepository).save(captor.capture());
            assertNull(captor.getValue().getPeriodType());
        }

        @Test
        void shouldThrowExceptionWhenEventPeriodIsInvalid() {
            LimitActivityEvent event = new LimitActivityEvent(USER_ID, LimitActivityType.ADDED_LIMIT, "INVALID",
                    new BigDecimal("1000.00"), null, OCCURRED_AT);

            assertThrows(IllegalArgumentException.class, () -> limitActivityService.handleEvent(event));

            verifyNoInteractions(limitActivityRepository);
        }
    }

    @Nested
    class GetLimitActivity {

        @Test
        void shouldReturnMappedActivitiesWhenUserHasActivities() {
            LimitActivity activity = LimitActivity.builder().userId(USER_ID).build();
            LimitActivityDto dto = new LimitActivityDto(
                    LimitActivityType.ADDED_LIMIT,
                    PeriodType.WEEKLY,
                    new BigDecimal("500.00"),
                    null,
                    OCCURRED_AT
            );

            when(limitActivityRepository.findByUserId(eq(USER_ID), any(Pageable.class))).thenReturn(List.of(activity));
            when(limitActivityMapper.mapToLimitActivity(activity)).thenReturn(dto);

            List<LimitActivityDto> result = limitActivityService.getLimitActivity(USER_ID, SortType.NEWEST, 1);

            assertEquals(List.of(dto), result);
            verify(limitActivityRepository).findByUserId(eq(USER_ID), any(Pageable.class));
            verify(limitActivityMapper).mapToLimitActivity(activity);
        }

        @Test
        void shouldReturnEmptyListWhenUserHasNoActivities() {
            when(limitActivityRepository.findByUserId(eq(USER_ID), any(Pageable.class))).thenReturn(List.of());

            List<LimitActivityDto> result = limitActivityService.getLimitActivity(USER_ID, SortType.OLDEST, 1);

            assertTrue(result.isEmpty());
            verifyNoInteractions(limitActivityMapper);
        }

        @Test
        void shouldThrowExceptionWhenPageIsNegative() {
            assertThrows(IllegalArgumentException.class, () -> limitActivityService.getLimitActivity(USER_ID, SortType.NEWEST, -1));
        }
    }
}
