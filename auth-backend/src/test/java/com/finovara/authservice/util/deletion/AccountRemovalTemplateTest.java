package com.finovara.authservice.util.deletion;

import com.finovara.authservice.sharedaccount.context.UserContextLoader;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountRepository;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.mainaccount.activity.event.sharedaccount.SharedAccountChangeHistoryActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SharedAccountChangeHistoryActivityType;
import com.finovara.contracts.outbox.OutboxService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountRemovalTemplateTest {

    @Mock private UserRepository userRepository;
    @Mock private OutboxService outboxService;
    @Mock private SharedAccountRepository sharedAccountRepository;
    @Mock private SharedAccountMemberRepository memberRepository;
    @Mock private UserContextLoader userContextLoader;
    @InjectMocks private AccountRemovalTemplate template;

    @Nested
    class HandleSharedAccountLeave {
        @Test
        void shouldPublishLeaveActivityWhenSharedAccountWasAlreadyRemoved() {
            when(sharedAccountRepository.findByIdForUpdate(10L)).thenReturn(Optional.empty());

            template.handleSharedAccountLeave(10L, 1L, "anna");

            ArgumentCaptor<SharedAccountChangeHistoryActivityEvent> event =
                    ArgumentCaptor.forClass(SharedAccountChangeHistoryActivityEvent.class);
            verify(outboxService).save(eq("User"), eq("1"), eq("shared-account.changed"), event.capture());
            assertEquals(SharedAccountChangeHistoryActivityType.LEFT_SHARED_ACCOUNT, event.getValue().type());
        }
    }
}
