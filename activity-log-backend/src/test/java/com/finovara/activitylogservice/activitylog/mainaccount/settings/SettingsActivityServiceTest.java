package com.finovara.activitylogservice.activitylog.mainaccount.settings;

import com.finovara.activitylogservice.activitylog.mainaccount.settings.dto.SettingsActivityDto;
import com.finovara.activitylogservice.activitylog.mainaccount.settings.dto.SettingsActivityFilterDto;
import com.finovara.activitylogservice.activitylog.mainaccount.settings.mapper.SettingsActivityMapper;
import com.finovara.activitylogservice.activitylog.mainaccount.settings.model.SettingsActivity;
import com.finovara.activitylogservice.activitylog.mainaccount.settings.repository.SettingsActivityRepository;
import com.finovara.activitylogservice.activitylog.mainaccount.settings.service.SettingsActivityService;
import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.util.SortType;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.mainaccount.activity.model.SettingType;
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
class SettingsActivityServiceTest {

    private static final Long USER_ID = 1L;
    private static final LocalDateTime OCCURRED_AT = LocalDateTime.of(2026, 5, 25, 14, 0);

    @Mock
    private SettingsActivityRepository settingsActivityRepository;

    @Mock
    private SettingsActivityMapper settingsActivityMapper;

    @InjectMocks
    private SettingsActivityService settingsActivityService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(settingsActivityService, "pageSize", 10);
    }

    @Nested
    class FilterSettingsActivity {

        @Test
        void shouldReturnFilteredActivitiesWhenMatchingActivitiesExist() {
            SettingsActivityFilterDto filter = new SettingsActivityFilterDto(
                   SettingActivityStatus.ENABLED,
                   SettingType.NOTIFICATION_PASSWORD_CHANGED,
                    LocalDate.of(2026, 5, 25)
            );
            SettingsActivity activity = SettingsActivity.builder().userId(USER_ID).build();
            SettingsActivityDto dto = new SettingsActivityDto(
                    SettingActivityStatus.ENABLED,
                    SettingType.NOTIFICATION_PASSWORD_CHANGED,
                    OCCURRED_AT
            );

            when(settingsActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), any(Pageable.class)))
                    .thenReturn(List.of(activity));
            when(settingsActivityMapper.mapToSettingActivity(activity)).thenReturn(dto);

            List<SettingsActivityDto> result = settingsActivityService.filterSettingsActivity(USER_ID, filter, 2);

            assertEquals(List.of(dto), result);
            verify(settingsActivityRepository).findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), any(Pageable.class));
        }

        @Test
        void shouldReturnEmptyListWhenNoActivitiesMatchFilter() {
            SettingsActivityFilterDto filter = new SettingsActivityFilterDto(null, null, null);
            when(settingsActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(null), any(Pageable.class))).thenReturn(List.of());

            List<SettingsActivityDto> result = settingsActivityService.filterSettingsActivity(USER_ID, filter, 0);

            assertTrue(result.isEmpty());
            verifyNoInteractions(settingsActivityMapper);
        }

        @Test
        void shouldThrowExceptionWhenFilterPageIsNegative() {
            SettingsActivityFilterDto filter = new SettingsActivityFilterDto(null, null, null);

            assertThrows(IllegalArgumentException.class, () -> settingsActivityService.filterSettingsActivity(USER_ID, filter, -1));
        }
    }

    @Nested
    class DeleteByUserId {

        @Test
        void shouldDeleteUserActivitiesWhenUserIdIsValid() {
            settingsActivityService.deleteByUserId(USER_ID);

            verify(settingsActivityRepository).findAllByUserId(USER_ID);
            verify(settingsActivityRepository).deleteAll(anyList());
        }
    }

    @Nested
    class HandleEvent {

        @Test
        void shouldSaveActivityWithEventValues() {
            SettingsActivityEvent event = new SettingsActivityEvent(
                    USER_ID,
                    SettingType.NOTIFICATION_PASSWORD_CHANGED,
                    SettingActivityStatus.ENABLED,
                    OCCURRED_AT
            );

            settingsActivityService.handleEvent(event);

            ArgumentCaptor<SettingsActivity> captor = ArgumentCaptor.forClass(SettingsActivity.class);
            verify(settingsActivityRepository).save(captor.capture());

            SettingsActivity activity = captor.getValue();
            assertEquals(USER_ID, activity.getUserId());
            assertEquals(event.settingType(), activity.getSettingType());
            assertEquals(event.status(), activity.getStatus());
            assertEquals(OCCURRED_AT, activity.getCreatedAt());
        }
    }

    @Nested
    class GetSettingsActivities {

        @Test
        void shouldReturnMappedActivitiesWhenUserHasActivities() {
            SettingsActivity activity = SettingsActivity.builder().userId(USER_ID).build();
            SettingsActivityDto dto = new SettingsActivityDto(
                    SettingActivityStatus.DISABLED,
                    SettingType.PIGGY_BANK_ROUND_UP,
                    OCCURRED_AT
            );

            when(settingsActivityRepository.findByUserId(eq(USER_ID), any(Pageable.class))).thenReturn(List.of(activity));
            when(settingsActivityMapper.mapToSettingActivity(activity)).thenReturn(dto);

            List<SettingsActivityDto> result = settingsActivityService.getSettingsActivities(USER_ID, SortType.NEWEST, 1);

            assertEquals(List.of(dto), result);
            verify(settingsActivityRepository).findByUserId(eq(USER_ID), any(Pageable.class));
            verify(settingsActivityMapper).mapToSettingActivity(activity);
        }

        @Test
        void shouldReturnEmptyListWhenUserHasNoActivities() {
            when(settingsActivityRepository.findByUserId(eq(USER_ID), any(Pageable.class))).thenReturn(List.of());

            List<SettingsActivityDto> result = settingsActivityService.getSettingsActivities(USER_ID, SortType.OLDEST, 1);

            assertTrue(result.isEmpty());
            verifyNoInteractions(settingsActivityMapper);
        }

        @Test
        void shouldThrowExceptionWhenPageIsNegative() {
            assertThrows(IllegalArgumentException.class, () -> settingsActivityService.getSettingsActivities(USER_ID, SortType.NEWEST, -1));
        }
    }
}
