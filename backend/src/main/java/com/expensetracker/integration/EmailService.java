package com.expensetracker.integration;

public interface EmailService {
    void sendSummaryEmail(String to, String subject, String htmlBody, String textBody);
}
