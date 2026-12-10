package com.finovara.authservice.util.sharedaccount.member;

import com.finovara.authservice.sharedaccount.model.SharedAccountMember;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SharedAccountMemberManagerTest {

    private static final Long USER_ID = 42L;

    @Mock
    private SharedAccountMemberRepository sharedAccountMemberRepository;

    @Mock
    private SharedAccountMember member;

    @InjectMocks
    private SharedAccountMemberManager manager;

    @Nested
    class GetByUserId {

        @Test
        void shouldReturnMemberWhenUserIdExists() {
            when(sharedAccountMemberRepository.findByUserId(USER_ID)).thenReturn(Optional.of(member));

            Optional<SharedAccountMember> result = manager.findByUserId(USER_ID);

            assertSame(member, result.orElseThrow());
            verify(sharedAccountMemberRepository).findByUserId(USER_ID);
        }

        @Test
        void shouldReturnEmptyWhenUserHasNoMembership() {
            when(sharedAccountMemberRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

            Optional<SharedAccountMember> result = manager.findByUserId(USER_ID);

            assertTrue(result.isEmpty());
            verify(sharedAccountMemberRepository).findByUserId(USER_ID);
        }
    }
}
