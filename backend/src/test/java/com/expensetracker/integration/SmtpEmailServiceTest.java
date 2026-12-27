package com.expensetracker.integration;

import com.expensetracker.config.AppProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SmtpEmailServiceTest {

    private JavaMailSender mailSender;
    private SmtpEmailService service;

    @BeforeEach
    void setUp() {
        mailSender = mock(JavaMailSender.class);

        AppProperties properties = new AppProperties(
                new AppProperties.Jwt("secret", 3600000),
                new AppProperties.Storage("storage"),
                new AppProperties.Mail("noreply@example.com"),
                new AppProperties.Worker(true, 1000, 5, 30, 3),
                new AppProperties.Cors(java.util.List.of("*"))
        );

        service = new SmtpEmailService(mailSender, properties);
    }

    @Test
    void sendSummaryEmailSuccessfullyTest() throws MessagingException {

        MimeMessage message = new MimeMessage(
                Session.getInstance(new Properties())
        );

        when(mailSender.createMimeMessage()).thenReturn(message);

        service.sendSummaryEmail(
                "user@gmail.com",
                "Monthly Summary",
                "<h1>Expense Summary</h1>",
                "Expense Summary"
        );

        verify(mailSender).createMimeMessage();
        verify(mailSender).send(message);

        assertEquals(
                "noreply@example.com",
                message.getFrom()[0].toString()
        );

        assertEquals(
                "user@gmail.com",
                message.getAllRecipients()[0].toString()
        );

        assertEquals("Monthly Summary", message.getSubject());
    }

    @Test
    void sendSummaryEmailWithHtmlAndTextTest() throws Exception {

        MimeMessage message = new MimeMessage(
                Session.getInstance(new Properties())
        );

        when(mailSender.createMimeMessage()).thenReturn(message);

        service.sendSummaryEmail(
                "user@gmail.com",
                "Test Subject",
                "<p>HTML content</p>",
                "Plain text content"
        );

        assertNotNull(message.getContent());

        verify(mailSender).send(message);
    }

    @Test
    void sendSummaryEmailWithInvalidRecipientThrowsIllegalStateExceptionTest() {

        MimeMessage message = new MimeMessage(
                Session.getInstance(new Properties())
        );

        when(mailSender.createMimeMessage()).thenReturn(message);

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> service.sendSummaryEmail(
                                "invalid email address",
                                "Subject",
                                "<p>HTML</p>",
                                "Text"
                        )
                );

        assertEquals(
                "Failed to construct summary email",
                exception.getMessage()
        );

        assertInstanceOf(
                MessagingException.class,
                exception.getCause()
        );

        verify(mailSender, never()).send(any(MimeMessage.class));
    }
}