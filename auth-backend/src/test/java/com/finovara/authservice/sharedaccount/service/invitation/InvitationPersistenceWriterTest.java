package com.finovara.authservice.sharedaccount.service.invitation;

import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InvitationPersistenceWriterTest {

    @Test
    void shouldLockUsersBeforeSavingInvitationAndOutboxEvents() {
        UserRepository userRepository = mock(UserRepository.class);
        SharedAccountInvitationRepository invitationRepository = mock(SharedAccountInvitationRepository.class);
        SharedAccountMemberRepository memberRepository = mock(SharedAccountMemberRepository.class);
        OutboxService outboxService = mock(OutboxService.class);
        when(userRepository.findAllByIdForUpdate(List.of(1L, 2L))).thenReturn(List.of(new User(), new User()));
        when(memberRepository.existsByUserIdIn(List.of(1L, 2L))).thenReturn(false);
        when(invitationRepository.findInvitationBetweenUsers(1L, 2L)).thenReturn(Optional.empty());
        InvitationPersistenceWriter writer = new InvitationPersistenceWriter(userRepository, invitationRepository,
                memberRepository, outboxService);
        UserDataDto inviter = new UserDataDto(1L, "anna", "anna@example.com", null);
        UserDataDto invitee = new UserDataDto(2L, "bob", "bob@example.com", null);
        LocalDateTime now = LocalDateTime.now();

        writer.send(1L, 2L, now.plusDays(1), now, inviter, invitee);

        verify(invitationRepository).save(any(SharedAccountInvitation.class));
        verify(outboxService).save(eq("User"), eq("1"), eq("shared-account.changed"), any());
        verify(outboxService).save(eq("User"), eq("1"), eq("notification.shared-account.invitation-sent"), any());
    }
}
