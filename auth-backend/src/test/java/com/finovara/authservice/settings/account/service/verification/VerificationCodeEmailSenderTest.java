package com.finovara.authservice.settings.account.service.verification;

import com.finovara.contracts.exception.serviceunavailable.ServiceUnavailableException;
import com.finovara.authservice.user.model.User;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VerificationCodeEmailSenderTest {

    @Mock
    private JavaMailSender javaMailSender;

    @InjectMocks
    private VerificationCodeEmailSender verificationCodeEmailSender;

    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(verificationCodeEmailSender, "recipientAddress", "test@finovara.com");
        user = new User();
        user.setId(1L);
        user.setUsername("TestUser");
    }

    @Nested
    class SendEmailChangeCode {

        @Test
        void shouldSendEmailChangeCodeWhenUserAndRecipientAreProvided() {
            MimeMessage message = stubMimeMessage();

            verificationCodeEmailSender.sendEmailChangeCode(user, "user@test.com", 123456);

            verify(javaMailSender).send(message);
        }

        @Test
        void shouldThrowServiceUnavailableWhenMimeMessageCreationFails() {
            when(javaMailSender.createMimeMessage()).thenThrow(new RuntimeException());

            assertThrows(ServiceUnavailableException.class,
                    () -> verificationCodeEmailSender.sendEmailChangeCode(user, "fail@test.com", 111111));
        }
    }

    @Nested
    class SendPasswordResetCode {

        @Test
        void shouldSendPasswordResetCodeWhenUserAndRecipientAreProvided() {
            MimeMessage message = stubMimeMessage();

            verificationCodeEmailSender.sendPasswordResetCode(user, "user@test.com", 654321);

            verify(javaMailSender).send(message);
        }

        @Test
        void shouldThrowServiceUnavailableWhenSendingPasswordResetCodeFails() {
            stubMimeMessage();
            doThrow(new RuntimeException()).when(javaMailSender).send(any(MimeMessage.class));

            assertThrows(ServiceUnavailableException.class,
                    () -> verificationCodeEmailSender.sendPasswordResetCode(user, "fail@test.com", 222222));
        }
    }

    @Nested
    class SendAuthorizationConfirmCode {

        @Test
        void shouldSendAuthorizationConfirmCodeWhenUserAndRecipientAreProvided() {
            MimeMessage message = stubMimeMessage();

            verificationCodeEmailSender.sendAuthorizationConfirmCode(user, "user@test.com", 612930);

            verify(javaMailSender).send(message);
        }
    }

    private MimeMessage stubMimeMessage() {
        MimeMessage message = mock(MimeMessage.class);
        when(javaMailSender.createMimeMessage()).thenReturn(message);
        return message;
    }
}