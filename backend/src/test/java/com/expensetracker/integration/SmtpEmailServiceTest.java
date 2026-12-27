package com.expensetracker.integration;

import com.expensetracker.config.AppProperties;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.List;
import java.util.Properties;

import static org.mockito.Mockito.*;

class SmtpEmailServiceTest {

    @Test
    void sendsMimeMessageViaMailSender() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        AppProperties props = new AppProperties(
                new AppProperties.Jwt("test-secret-at-least-32-characters-long", 3600000),
                new AppProperties.Storage("./target/tmp"),
                new AppProperties.Mail("no-reply@test.com"),
                new AppProperties.Worker(true, 2000, 10, 60, 5),
                new AppProperties.Cors(List.of("*"))
        );

        SmtpEmailService service = new SmtpEmailService(mailSender, props);
        service.sendSummaryEmail("to@test.com", "Subject", "<p>Hi</p>", "Hi");

        verify(mailSender).send(mimeMessage);
    }
}
