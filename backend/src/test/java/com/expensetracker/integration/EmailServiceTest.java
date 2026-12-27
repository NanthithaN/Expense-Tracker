package com.expensetracker.integration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmailServiceTest {

    @Test
    void sendSummaryEmailContractTest() {

        String[] received = new String[4];

        EmailService service = (to, subject, htmlBody, textBody) -> {
            received[0] = to;
            received[1] = subject;
            received[2] = htmlBody;
            received[3] = textBody;
        };

        service.sendSummaryEmail(
                "user@gmail.com",
                "Monthly Summary",
                "<h1>Summary</h1>",
                "Summary"
        );

        assertEquals("user@gmail.com", received[0]);
        assertEquals("Monthly Summary", received[1]);
        assertEquals("<h1>Summary</h1>", received[2]);
        assertEquals("Summary", received[3]);
    }
}