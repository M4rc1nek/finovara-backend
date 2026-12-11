package com.finovara.authservice.util.sharedaccount.invitation;

import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SharedAccountInvitationManagerTest {

    private static final List<Long> USER_IDS = List.of(1L, 2L);

    @Mock
    private SharedAccountInvitationRepository sharedAccountInvitationRepository;

    @Mock
    private SharedAccountInvitation invitation;

    @InjectMocks
    private SharedAccountInvitationManager manager;

    @Nested
    class GetAllInvolvingUsers {

        @Test
        void shouldReturnInvitationsInvolvingUsersWhenUserIdsAreProvided() {
            when(sharedAccountInvitationRepository.findAllInvolvingUsers(USER_IDS)).thenReturn(List.of(invitation));

            List<SharedAccountInvitation> result = manager.getAllInvolvingUsers(USER_IDS);

            assertSame(invitation, result.get(0));
            verify(sharedAccountInvitationRepository).findAllInvolvingUsers(USER_IDS);
        }

        @Test
        void shouldReturnEmptyWhenNoInvitationsInvolveUsers() {
            when(sharedAccountInvitationRepository.findAllInvolvingUsers(USER_IDS)).thenReturn(List.of());

            List<SharedAccountInvitation> result = manager.getAllInvolvingUsers(USER_IDS);

            assertTrue(result.isEmpty());
            verify(sharedAccountInvitationRepository).findAllInvolvingUsers(USER_IDS);
        }
    }
}
