package com.finovara.activitylogservice.activitylog.mainaccount.sharedaccount.service;

import com.finovara.activitylogservice.activitylog.mainaccount.sharedaccount.dto.SharedAccountChangeHistoryActivityDto;
import com.finovara.activitylogservice.activitylog.mainaccount.sharedaccount.dto.SharedAccountChangeHistoryActivityFilterDto;
import com.finovara.activitylogservice.activitylog.mainaccount.sharedaccount.mapper.SharedAccountActivityMapper;
import com.finovara.activitylogservice.activitylog.mainaccount.sharedaccount.model.SharedAccountChangeHistoryActivity;
import com.finovara.activitylogservice.activitylog.mainaccount.sharedaccount.repository.SharedAccountChangeHistoryActivityRepository;
import com.finovara.activitylogservice.feignclient.AuthBackendClient;
import com.finovara.contracts.mainaccount.activity.event.sharedaccount.SharedAccountChangeHistoryActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SharedAccountChangeHistoryActivityType;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.contracts.util.SortType;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SharedAccountChangeHistoryActivityServiceTest {

    private static final Long USER_ID = 1L;
    private static final SortType SORT = SortType.NEWEST;
    private static final int PAGE_SIZE = 10;
    private static final LocalDate CREATED_DATE = LocalDate.of(2026, 2, 12);
    private static final LocalDateTime OCCURRED_AT = LocalDateTime.of(2026, 2, 12, 3, 2);
    private static final SharedAccountChangeHistoryActivityType ACTIVITY_TYPE = SharedAccountChangeHistoryActivityType.LEFT_SHARED_ACCOUNT;

    @Mock
    private SharedAccountChangeHistoryActivityRepository sharedAccountChangeHistoryActivityRepository;

    @Mock
    private SharedAccountActivityMapper sharedAccountActivityMapper;

    @Mock
    private AuthBackendClient authBackendClient;

    @InjectMocks
    private SharedAccountChangeHistoryActivityService sharedAccountChangeHistoryActivityService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(sharedAccountChangeHistoryActivityService, "pageSize", PAGE_SIZE);
    }

    @Nested
    class HandleEvent {

        @Test
        void shouldSaveActivityWhenEventIsValid() {
            SharedAccountChangeHistoryActivityEvent event = mock(SharedAccountChangeHistoryActivityEvent.class);
            when(event.userId()).thenReturn(1L);
            when(event.type()).thenReturn(ACTIVITY_TYPE);
            when(event.refundedBalance()).thenReturn(BigDecimal.TEN);
            when(event.coFounderUsername()).thenReturn("cofounder");
            when(event.coFounderEmail()).thenReturn("cofounder@finovara.com");
            when(event.occurredAt()).thenReturn(OCCURRED_AT);

            sharedAccountChangeHistoryActivityService.handleEvent(event);

            ArgumentCaptor<SharedAccountChangeHistoryActivity> captor = ArgumentCaptor.forClass(SharedAccountChangeHistoryActivity.class);
            verify(sharedAccountChangeHistoryActivityRepository, times(1)).save(captor.capture());

            SharedAccountChangeHistoryActivity savedActivity = captor.getValue();
            assertEquals(1L, savedActivity.getUserId());
            assertEquals(ACTIVITY_TYPE, savedActivity.getType());
            assertEquals(BigDecimal.TEN, savedActivity.getRefundedBalance());
            assertEquals("cofounder", savedActivity.getCoFounderUsername());
            assertEquals("cofounder@finovara.com", savedActivity.getCoFounderEmail());
            assertEquals(OCCURRED_AT, savedActivity.getCreatedAt());
        }

        @Test
        void shouldCallRepositorySaveExactlyOnceWhenEventIsValid() {
            SharedAccountChangeHistoryActivityEvent event = mock(SharedAccountChangeHistoryActivityEvent.class);
            when(event.userId()).thenReturn(2L);

            sharedAccountChangeHistoryActivityService.handleEvent(event);

            verify(sharedAccountChangeHistoryActivityRepository, times(1)).save(any(SharedAccountChangeHistoryActivity.class));
        }

        @Test
        void shouldThrowExceptionWhenEventIsNull() {
            assertThrows(NullPointerException.class, () -> sharedAccountChangeHistoryActivityService.handleEvent(null));
        }

        @Test
        void shouldThrowExceptionWhenRepositorySaveFails() {
            SharedAccountChangeHistoryActivityEvent event = mock(SharedAccountChangeHistoryActivityEvent.class);
            when(event.userId()).thenReturn(3L);
            when(sharedAccountChangeHistoryActivityRepository.save(any(SharedAccountChangeHistoryActivity.class)))
                    .thenThrow(new RuntimeException("database error"));

            assertThrows(RuntimeException.class, () -> sharedAccountChangeHistoryActivityService.handleEvent(event));
        }

        @Test
        void shouldNotCallMapperWhenHandlingEvent() {
            SharedAccountChangeHistoryActivityEvent event = mock(SharedAccountChangeHistoryActivityEvent.class);
            when(event.userId()).thenReturn(4L);

            sharedAccountChangeHistoryActivityService.handleEvent(event);

            verifyNoInteractions(sharedAccountActivityMapper);
        }
    }

    @Nested
    class GetSharedAccountActivity {

        @Test
        void shouldReturnMappedActivitiesWhenActivitiesExist() {
            Long userId = 1L;
            SortType sortType = SORT;

            SharedAccountChangeHistoryActivity entity = SharedAccountChangeHistoryActivity.builder()
                    .userId(userId)
                    .build();
            SharedAccountChangeHistoryActivityDto dto = new SharedAccountChangeHistoryActivityDto(
                    ACTIVITY_TYPE,
                    BigDecimal.TEN,
                    "cofounder",
                    "cofounder@finovara.com",
                    OCCURRED_AT
            );

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(eq(userId), any(Pageable.class)))
                    .thenReturn(List.of(entity));
            when(sharedAccountActivityMapper.mapToSharedAccountActivity(entity)).thenReturn(dto);

            List<SharedAccountChangeHistoryActivityDto> result = sharedAccountChangeHistoryActivityService.getSharedAccountActivity(userId, sortType, 1);

            assertEquals(1, result.size());
            assertEquals(dto, result.getFirst());
        }

        @Test
        void shouldReturnEmptyListWhenNoActivitiesExist() {
            Long userId = 1L;
            SortType sortType = SORT;

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(eq(userId), any(Pageable.class)))
                    .thenReturn(List.of());

            List<SharedAccountChangeHistoryActivityDto> result = sharedAccountChangeHistoryActivityService.getSharedAccountActivity(userId, sortType, 1);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldCallRepositoryWithGivenUserIdWhenFetchingActivities() {
            Long userId = 7L;
            SortType sortType = SORT;

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(eq(userId), any(Pageable.class)))
                    .thenReturn(List.of());

            sharedAccountChangeHistoryActivityService.getSharedAccountActivity(userId, sortType, 1);

            verify(sharedAccountChangeHistoryActivityRepository, times(1)).findByUserId(eq(userId), any(Pageable.class));
        }

        @Test
        void shouldMapEachReturnedEntityWhenFetchingActivities() {
            Long userId = 5L;
            SortType sortType = SORT;

            SharedAccountChangeHistoryActivity firstEntity = SharedAccountChangeHistoryActivity.builder().userId(userId).build();
            SharedAccountChangeHistoryActivity secondEntity = SharedAccountChangeHistoryActivity.builder().userId(userId).build();

            SharedAccountChangeHistoryActivityDto firstDto = new SharedAccountChangeHistoryActivityDto(
                    ACTIVITY_TYPE, BigDecimal.ONE, "first", "first@finovara.com", OCCURRED_AT
            );
            SharedAccountChangeHistoryActivityDto secondDto = new SharedAccountChangeHistoryActivityDto(
                    ACTIVITY_TYPE, BigDecimal.TWO, "second", "second@finovara.com", OCCURRED_AT
            );

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(eq(userId), any(Pageable.class)))
                    .thenReturn(List.of(firstEntity, secondEntity));
            when(sharedAccountActivityMapper.mapToSharedAccountActivity(firstEntity)).thenReturn(firstDto);
            when(sharedAccountActivityMapper.mapToSharedAccountActivity(secondEntity)).thenReturn(secondDto);

            sharedAccountChangeHistoryActivityService.getSharedAccountActivity(userId, sortType, 1);

            verify(sharedAccountActivityMapper, times(1)).mapToSharedAccountActivity(firstEntity);
            verify(sharedAccountActivityMapper, times(1)).mapToSharedAccountActivity(secondEntity);
        }

        @Test
        void shouldThrowExceptionWhenRepositoryThrowsException() {
            Long userId = 1L;
            SortType sortType = SORT;

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(eq(userId), any(Pageable.class)))
                    .thenThrow(new RuntimeException("query failed"));

            assertThrows(RuntimeException.class, () -> sharedAccountChangeHistoryActivityService.getSharedAccountActivity(userId, sortType, 1));
        }

        @Test
        void shouldThrowExceptionWhenMapperThrowsException() {
            Long userId = 1L;
            SortType sortType = SORT;
            SharedAccountChangeHistoryActivity entity = SharedAccountChangeHistoryActivity.builder().userId(userId).build();

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(eq(userId), any(Pageable.class)))
                    .thenReturn(List.of(entity));
            when(sharedAccountActivityMapper.mapToSharedAccountActivity(entity))
                    .thenThrow(new RuntimeException("mapping failed"));

            assertThrows(RuntimeException.class, () -> sharedAccountChangeHistoryActivityService.getSharedAccountActivity(userId, sortType, 1));
        }

        @Test
        void shouldThrowExceptionWhenUserIdIsNull() {
            SortType sortType = SORT;

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(eq(null), any(Pageable.class)))
                    .thenThrow(new IllegalArgumentException("userId must not be null"));

            assertThrows(IllegalArgumentException.class, () -> sharedAccountChangeHistoryActivityService.getSharedAccountActivity(null, sortType, 1));
        }

        @Test
        void shouldThrowExceptionWhenPageIsNegative() {
            assertThrows(IllegalArgumentException.class,
                    () -> sharedAccountChangeHistoryActivityService.getSharedAccountActivity(USER_ID, SortType.NEWEST, -1));
        }
    }

    @Nested
    class ConfirmPassword {

        @Test
        void shouldDelegatePasswordVerificationWhenDtoIsProvided() {
            ConfirmPasswordDto confirmPasswordDto = new ConfirmPasswordDto("Secret123");

            sharedAccountChangeHistoryActivityService.confirmPassword(USER_ID, confirmPasswordDto);

            verify(authBackendClient).verifyPassword(USER_ID, confirmPasswordDto);
        }

        @Test
        void shouldPropagateExceptionWhenPasswordVerificationFails() {
            ConfirmPasswordDto confirmPasswordDto = new ConfirmPasswordDto("Secret123");
            doThrow(new IllegalArgumentException("invalid password")).when(authBackendClient)
                    .verifyPassword(USER_ID, confirmPasswordDto);

            assertThrows(IllegalArgumentException.class,
                    () -> sharedAccountChangeHistoryActivityService.confirmPassword(USER_ID, confirmPasswordDto));
        }
    }

    @Nested
    class GetRepositoryFindByUserId {

        @Test
        void shouldReturnActivitiesWhenRepositoryReturnsResults() {
            Long userId = 1L;
            Pageable pageable = mock(Pageable.class);
            SharedAccountChangeHistoryActivity entity = SharedAccountChangeHistoryActivity.builder().userId(userId).build();

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(userId, pageable)).thenReturn(List.of(entity));

            List<SharedAccountChangeHistoryActivity> result = sharedAccountChangeHistoryActivityService.getRepositoryFindByUserId(userId, pageable);

            assertEquals(1, result.size());
            assertEquals(entity, result.getFirst());
        }

        @Test
        void shouldReturnEmptyListWhenRepositoryReturnsNoResults() {
            Long userId = 1L;
            Pageable pageable = mock(Pageable.class);

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(userId, pageable)).thenReturn(List.of());

            List<SharedAccountChangeHistoryActivity> result = sharedAccountChangeHistoryActivityService.getRepositoryFindByUserId(userId, pageable);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldThrowExceptionWhenRepositoryFails() {
            Long userId = 1L;
            Pageable pageable = mock(Pageable.class);

            when(sharedAccountChangeHistoryActivityRepository.findByUserId(userId, pageable))
                    .thenThrow(new RuntimeException("connection lost"));

            assertThrows(RuntimeException.class, () -> sharedAccountChangeHistoryActivityService.getRepositoryFindByUserId(userId, pageable));
        }
    }

    @Nested
    class MapToDto {

        @Test
        void shouldReturnDtoWhenEntityIsValid() {
            SharedAccountChangeHistoryActivity entity = SharedAccountChangeHistoryActivity.builder().userId(1L).build();
            SharedAccountChangeHistoryActivityDto dto = new SharedAccountChangeHistoryActivityDto(
                    ACTIVITY_TYPE,
                    BigDecimal.TEN,
                    "cofounder",
                    "cofounder@finovara.com",
                    OCCURRED_AT
            );

            when(sharedAccountActivityMapper.mapToSharedAccountActivity(entity)).thenReturn(dto);

            SharedAccountChangeHistoryActivityDto result = sharedAccountChangeHistoryActivityService.mapToDto(entity);

            assertEquals(dto, result);
        }

        @Test
        void shouldReturnNullWhenMapperReturnsNull() {
            SharedAccountChangeHistoryActivity entity = SharedAccountChangeHistoryActivity.builder().userId(1L).build();

            when(sharedAccountActivityMapper.mapToSharedAccountActivity(entity)).thenReturn(null);

            SharedAccountChangeHistoryActivityDto result = sharedAccountChangeHistoryActivityService.mapToDto(entity);

            assertNull(result);
        }

        @Test
        void shouldThrowExceptionWhenMapperFails() {
            SharedAccountChangeHistoryActivity entity = SharedAccountChangeHistoryActivity.builder().userId(1L).build();

            when(sharedAccountActivityMapper.mapToSharedAccountActivity(entity))
                    .thenThrow(new RuntimeException("mapping error"));

            assertThrows(RuntimeException.class, () -> sharedAccountChangeHistoryActivityService.mapToDto(entity));
        }
    }

    @Nested
    class FilterSharedAccountActivity {

        @Test
        void shouldReturnFilteredActivitiesWhenCreatedDateMatches() {
            SharedAccountChangeHistoryActivityFilterDto filter = new SharedAccountChangeHistoryActivityFilterDto(
                    SharedAccountChangeHistoryActivityType.LEFT_SHARED_ACCOUNT,
                    BigDecimal.TEN,
                    "cofounder",
                    "cofounder@finovara.com",
                    CREATED_DATE
            );
            SharedAccountChangeHistoryActivity activity = SharedAccountChangeHistoryActivity.builder().userId(USER_ID).build();
            SharedAccountChangeHistoryActivityDto dto = new SharedAccountChangeHistoryActivityDto(
                    SharedAccountChangeHistoryActivityType.LEFT_SHARED_ACCOUNT,
                    BigDecimal.TEN,
                    "cofounder",
                    "cofounder@finovara.com",
                    OCCURRED_AT
            );

            when(sharedAccountChangeHistoryActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), any(Pageable.class)))
                    .thenReturn(List.of(activity));
            when(sharedAccountActivityMapper.mapToSharedAccountActivity(activity)).thenReturn(dto);

            List<SharedAccountChangeHistoryActivityDto> result = sharedAccountChangeHistoryActivityService.filterSharedAccountActivity(USER_ID, filter, 1);

            assertEquals(List.of(dto), result);
            verify(sharedAccountChangeHistoryActivityRepository).findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), any(Pageable.class));
        }

        @Test
        void shouldReturnEmptyListWhenNoActivitiesMatchFilter() {
            SharedAccountChangeHistoryActivityFilterDto filter = new SharedAccountChangeHistoryActivityFilterDto(null, null, null, null, null);
            when(sharedAccountChangeHistoryActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(null), any(Pageable.class)))
                    .thenReturn(List.of());

            List<SharedAccountChangeHistoryActivityDto> result = sharedAccountChangeHistoryActivityService.filterSharedAccountActivity(USER_ID, filter, 0);

            assertTrue(result.isEmpty());
            verifyNoInteractions(sharedAccountActivityMapper);
        }

        @Test
        void shouldThrowExceptionWhenFilterPageIsNegative() {
            SharedAccountChangeHistoryActivityFilterDto filter = new SharedAccountChangeHistoryActivityFilterDto(null, null, null, null, null);

            assertThrows(IllegalArgumentException.class,
                    () -> sharedAccountChangeHistoryActivityService.filterSharedAccountActivity(USER_ID, filter, -1));
        }
    }

    @Nested
    class DeleteByUserId {

        @Test
        void shouldDeleteActivitiesWhenUserIdIsValid() {
            Long userId = 1L;
            List<SharedAccountChangeHistoryActivity> activities = List.of(SharedAccountChangeHistoryActivity.builder().userId(userId).build());
            when(sharedAccountChangeHistoryActivityRepository.findAllByUserId(userId)).thenReturn(activities);

            sharedAccountChangeHistoryActivityService.deleteByUserId(userId);

            verify(sharedAccountChangeHistoryActivityRepository, times(1)).findAllByUserId(userId);
            verify(sharedAccountChangeHistoryActivityRepository, times(1)).deleteAll(activities);
        }

        @Test
        void shouldCallRepositoryExactlyOnceWhenDeletingActivities() {
            Long userId = 2L;
            when(sharedAccountChangeHistoryActivityRepository.findAllByUserId(userId)).thenReturn(List.of());

            sharedAccountChangeHistoryActivityService.deleteByUserId(userId);

            verify(sharedAccountChangeHistoryActivityRepository, times(1)).findAllByUserId(anyLong());
            verify(sharedAccountChangeHistoryActivityRepository, times(1)).deleteAll(List.of());
        }

        @Test
        void shouldThrowExceptionWhenRepositoryDeleteFails() {
            Long userId = 1L;
            List<SharedAccountChangeHistoryActivity> activities = List.of(SharedAccountChangeHistoryActivity.builder().userId(userId).build());
            when(sharedAccountChangeHistoryActivityRepository.findAllByUserId(userId)).thenReturn(activities);
            doThrow(new RuntimeException("delete failed"))
                    .when(sharedAccountChangeHistoryActivityRepository).deleteAll(activities);

            assertThrows(RuntimeException.class, () -> sharedAccountChangeHistoryActivityService.deleteByUserId(userId));
        }

        @Test
        void shouldThrowExceptionWhenUserIdIsNull() {
            when(sharedAccountChangeHistoryActivityRepository.findAllByUserId(null)).thenReturn(List.of());
            doThrow(new IllegalArgumentException("userId must not be null"))
                    .when(sharedAccountChangeHistoryActivityRepository).deleteAll(List.of());

            assertThrows(IllegalArgumentException.class, () -> sharedAccountChangeHistoryActivityService.deleteByUserId(null));
        }

        @Test
        void shouldNotCallMapperWhenDeletingActivities() {
            Long userId = 1L;
            when(sharedAccountChangeHistoryActivityRepository.findAllByUserId(userId)).thenReturn(List.of());

            sharedAccountChangeHistoryActivityService.deleteByUserId(userId);

            verifyNoInteractions(sharedAccountActivityMapper);
        }
    }
}
