package com.finovara.authservice.sharedaccount.service.invitation;

import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.authservice.user.model.User;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class InvitationPersistenceWriterTest {

    @Mock private UserManagerService userManagerService;
    @Mock private SharedAccountInvitationRepository invitationRepository;
    @Mock private SharedAccountMemberRepository memberRepository;
    @Mock private OutboxService outboxService;
    @InjectMocks private InvitationPersistenceWriter writer;

    @Nested
    class SendInvitation {
        private UserDataDto inviter;
        private UserDataDto invitee;
        private LocalDateTime now;

        @BeforeEach
        void setUp() {
            inviter = new UserDataDto(1L, "anna", "anna@example.com", null);
            invitee = new UserDataDto(2L, "bob", "bob@example.com", null);
            now = LocalDateTime.now();
        }

        @Test
        void shouldSaveInvitationAndPublishEventsWhenUsersAreLocked() {
            when(userManagerService.getUsersByIdsForUpdateOrThrow(List.of(1L, 2L))).thenReturn(List.of(new User(), new User()));
            when(memberRepository.existsByUserIdIn(List.of(1L, 2L))).thenReturn(false);
            when(invitationRepository.findInvitationBetweenUsers(1L, 2L)).thenReturn(Optional.empty());

            writer.send(1L, 2L, now.plusDays(1), now, inviter, invitee);

            verify(invitationRepository).save(any(SharedAccountInvitation.class));
            verify(outboxService).save(eq("User"), eq("1"), eq("shared-account.changed"), any());
            verify(outboxService).save(eq("User"), eq("1"), eq("notification.shared-account.invitation-sent"), any());
        }

        @Test
        void shouldThrowExceptionWhenUsersCannotBeLocked() {
            when(userManagerService.getUsersByIdsForUpdateOrThrow(List.of(1L, 2L)))
                    .thenThrow(new RequestedEntityNotFoundException("User not found"));

            assertThrows(RequestedEntityNotFoundException.class,
                    () -> writer.send(1L, 2L, now.plusDays(1), now, inviter, invitee));

            verify(invitationRepository, never()).save(any(SharedAccountInvitation.class));
        }
    }
}
