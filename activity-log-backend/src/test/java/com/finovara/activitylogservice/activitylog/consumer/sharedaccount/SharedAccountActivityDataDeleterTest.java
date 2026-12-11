package com.finovara.activitylogservice.activitylog.consumer.sharedaccount;

import com.finovara.activitylogservice.activitylog.sharedaccount.model.SharedAccountActivityLog;
import com.finovara.activitylogservice.activitylog.sharedaccount.repository.SharedAccountActivityLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SharedAccountActivityDataDeleterTest {

    private static final Long OWNER_ID = 1L;
    private static final Long MEMBER_ID = 2L;
    private static final List<SharedAccountActivityLog> ACTIVITIES = List.of();

    @Mock
    private SharedAccountActivityLogRepository sharedAccountActivityLogRepository;

    @InjectMocks
    private SharedAccountActivityDataDeleter sharedAccountActivityDataDeleter;

    @Nested
    class DeleteSharedAccountActivityLogData {

        @BeforeEach
        void setUp() {
            when(sharedAccountActivityLogRepository.findAllByOwnerIdAndMemberId(any(), any())).thenReturn(ACTIVITIES);
        }

        @Test
        void shouldDeleteActivityLogsWhenOwnerAndMemberIdsAreProvided() {
            sharedAccountActivityDataDeleter.deleteSharedAccountActivityLogData(OWNER_ID, MEMBER_ID);

            verify(sharedAccountActivityLogRepository).findAllByOwnerIdAndMemberId(OWNER_ID, MEMBER_ID);
            verify(sharedAccountActivityLogRepository).deleteAll(ACTIVITIES);
            verifyNoMoreInteractions(sharedAccountActivityLogRepository);
        }

        @Test
        void shouldForwardNullOwnerIdWhenDeletingActivityLogs() {
            sharedAccountActivityDataDeleter.deleteSharedAccountActivityLogData(null, MEMBER_ID);

            verify(sharedAccountActivityLogRepository).findAllByOwnerIdAndMemberId(null, MEMBER_ID);
            verify(sharedAccountActivityLogRepository).deleteAll(ACTIVITIES);
        }

        @Test
        void shouldForwardNullMemberIdWhenDeletingActivityLogs() {
            sharedAccountActivityDataDeleter.deleteSharedAccountActivityLogData(OWNER_ID, null);

            verify(sharedAccountActivityLogRepository).findAllByOwnerIdAndMemberId(OWNER_ID, null);
            verify(sharedAccountActivityLogRepository).deleteAll(ACTIVITIES);
        }

        @Test
        void shouldForwardNullIdsWhenDeletingActivityLogs() {
            sharedAccountActivityDataDeleter.deleteSharedAccountActivityLogData(null, null);

            verify(sharedAccountActivityLogRepository).findAllByOwnerIdAndMemberId(null, null);
            verify(sharedAccountActivityLogRepository).deleteAll(ACTIVITIES);
        }

        @Test
        void shouldForwardEqualIdsWhenDeletingActivityLogs() {
            sharedAccountActivityDataDeleter.deleteSharedAccountActivityLogData(OWNER_ID, OWNER_ID);

            verify(sharedAccountActivityLogRepository).findAllByOwnerIdAndMemberId(OWNER_ID, OWNER_ID);
            verify(sharedAccountActivityLogRepository).deleteAll(ACTIVITIES);
        }

        @Test
        void shouldThrowExceptionWhenRepositoryDeleteFails() {
            doThrow(new IllegalStateException()).when(sharedAccountActivityLogRepository).deleteAll(ACTIVITIES);

            assertThrows(IllegalStateException.class, () -> sharedAccountActivityDataDeleter.deleteSharedAccountActivityLogData(OWNER_ID, MEMBER_ID));
        }
    }
}