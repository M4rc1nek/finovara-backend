package com.finovara.securitymonitoring.util.email;

import com.finovara.contracts.exception.serviceunavailable.ServiceUnavailableException;
import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

@ExtendWith(MockitoExtension.class)
class EmailTemplateServiceTest {

    private static final String SENDER_ADDRESS = "no-reply@finovara.com";
    private static final String RECIPIENT_EMAIL = "recipient@example.com";
    private static final String SUBJECT = "Test subject";
    private static final String TEMPLATE_PATH = "email/security-authorization-code.html";

    @Mock
    private JavaMailSender javaMailSender;

    @InjectMocks
    private EmailTemplateService service;

    private MimeMessage mimeMessage;

    @BeforeEach
    void setUp() {
        mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        setField(service, "senderAddress", SENDER_ADDRESS);
        when(javaMailSender.createMimeMessage()).thenReturn(mimeMessage);
    }

    @Nested
    class SendEmail {

        @Test
        void shouldSendEmailWhenTemplateExists() {
            service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, Collections.emptyMap());

            verify(javaMailSender).createMimeMessage();
            verify(javaMailSender).send(mimeMessage);
        }

        @Test
        void shouldSendEmailWhenPlaceholdersAreProvided() {
            Map<String, String> placeholders = Map.of("name", "John", "code", "123456");

            service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, placeholders);

            verify(javaMailSender).send(mimeMessage);
            MimeMultipart content = (MimeMultipart) assertDoesNotThrow(mimeMessage::getContent);
            String html = assertDoesNotThrow(() -> findHtmlBody(content));
            assertTrue(html.contains("123456"));
            assertFalse(html.contains("{code}"));
        }

        @Test
        void shouldSendEmailWhenPlaceholdersAreEmpty() {
            service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, Collections.emptyMap());

            verify(javaMailSender).send(mimeMessage);
        }

        @Test
        void shouldThrowExceptionWhenMimeMessageCreationFails() {
            when(javaMailSender.createMimeMessage()).thenThrow(new RuntimeException());

            assertThrows(ServiceUnavailableException.class, () -> service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, Collections.emptyMap()));

            verify(javaMailSender).createMimeMessage();
            verify(javaMailSender, never()).send(mimeMessage);
        }

        @Test
        void shouldThrowExceptionWhenTemplateDoesNotExist() {
            assertThrows(ServiceUnavailableException.class, () -> service.sendEmail(RECIPIENT_EMAIL, SUBJECT, "templates/not-existing.html", Collections.emptyMap()));

            verify(javaMailSender).createMimeMessage();
            verify(javaMailSender, never()).send(mimeMessage);
        }

        @Test
        void shouldThrowExceptionWhenTemplatePathIsNull() {
            assertThrows(ServiceUnavailableException.class, () -> service.sendEmail(RECIPIENT_EMAIL, SUBJECT, null, Collections.emptyMap()));

            verify(javaMailSender).createMimeMessage();
            verify(javaMailSender, never()).send(mimeMessage);
        }

        @Test
        void shouldThrowExceptionWhenPlaceholdersAreNull() {
            assertThrows(ServiceUnavailableException.class, () -> service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, null));

            verify(javaMailSender).createMimeMessage();
            verify(javaMailSender, never()).send(mimeMessage);
        }

        @Test
        void shouldThrowExceptionWhenSendFails() {
            doThrow(new RuntimeException()).when(javaMailSender).send(mimeMessage);

            assertThrows(ServiceUnavailableException.class, () -> service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, Collections.emptyMap()));

            verify(javaMailSender).send(mimeMessage);
        }

        @Test
        void shouldSetRecipientWhenEmailIsSent() {
            service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, Collections.emptyMap());

            Address[] recipients = assertDoesNotThrow(() -> mimeMessage.getRecipients(Message.RecipientType.TO));

            assertNotNull(recipients);
            assertEquals(1, recipients.length);
            assertEquals(RECIPIENT_EMAIL, recipients[0].toString());
        }

        @Test
        void shouldSetSubjectWhenEmailIsSent() {
            service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, Collections.emptyMap());

            assertEquals(SUBJECT, assertDoesNotThrow(() -> mimeMessage.getSubject()));
        }

        @Test
        void shouldSetSenderWhenEmailIsSent() {
            service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, Collections.emptyMap());

            Address[] from = assertDoesNotThrow(() -> mimeMessage.getFrom());

            assertNotNull(from);
            assertEquals(1, from.length);
            assertEquals("Finovara <" + SENDER_ADDRESS + ">", from[0].toString());
        }

        @Test
        void shouldSetReplyToWhenEmailIsSent() {
            service.sendEmail(RECIPIENT_EMAIL, SUBJECT, TEMPLATE_PATH, Collections.emptyMap());

            Address[] replyTo = assertDoesNotThrow(() -> mimeMessage.getReplyTo());

            assertNotNull(replyTo);
            assertEquals(1, replyTo.length);
            assertEquals(SENDER_ADDRESS, replyTo[0].toString());
        }

        @Test
        void shouldThrowExceptionWhenRecipientEmailIsNull() {
            assertThrows(ServiceUnavailableException.class, () -> service.sendEmail(null, SUBJECT, TEMPLATE_PATH, Collections.emptyMap()));

            verify(javaMailSender).createMimeMessage();
            verify(javaMailSender, never()).send(mimeMessage);
        }

        @Test
        void shouldThrowExceptionWhenRecipientEmailIsEmpty() {
            assertThrows(ServiceUnavailableException.class, () -> service.sendEmail("", SUBJECT, TEMPLATE_PATH, Collections.emptyMap()));

            verify(javaMailSender).createMimeMessage();
            verify(javaMailSender, never()).send(mimeMessage);
        }
    }

    private String findHtmlBody(MimeMultipart multipart) throws IOException, MessagingException {
        for (int index = 0; index < multipart.getCount(); index++) {
            MimeBodyPart bodyPart = (MimeBodyPart) multipart.getBodyPart(index);
            Object content = bodyPart.getContent();
            if (content instanceof String html) {
                return html;
            }
            if (content instanceof MimeMultipart nestedMultipart) {
                return findHtmlBody(nestedMultipart);
            }
        }
        throw new MessagingException("HTML body not found");
    }
}
