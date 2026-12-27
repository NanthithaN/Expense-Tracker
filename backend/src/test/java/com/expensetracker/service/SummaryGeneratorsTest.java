package com.expensetracker.service;

import com.expensetracker.dto.DashboardDtos.CategoryBreakdownItem;
import com.expensetracker.dto.DashboardDtos.TopExpenseItem;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;
import com.expensetracker.integration.EmailService;
import com.expensetracker.integration.FileStorageService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SummaryGeneratorsTest {

    @Test
    void csvAndEmailGeneratorsDeliverFullInvoiceAndSummary() {
        SummaryCalculator calc = mock(SummaryCalculator.class);
        FileStorageService storage = mock(FileStorageService.class);
        EmailService email = mock(EmailService.class);

        User user = new User("Alice", "alice@test.com", "pw", Role.USER);
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 26);
        SummaryData data = new SummaryData(
                1L, from, to, new BigDecimal("500.00"), 1L,
                List.of(new CategoryBreakdownItem(1L, "Lunch", "#16A34A", new BigDecimal("500.00"), new BigDecimal("100.00"), 1L)),
                List.of(new TopExpenseItem(1L, "Meal", new BigDecimal("500.00"), to, "Lunch", "Food", "Lunch"))
        );

        CsvSummaryGenerator csvGen = new CsvSummaryGenerator(calc, storage);
        EmailSummaryGenerator emailGen = new EmailSummaryGenerator(calc, email);
        assertEquals(DeliveryMethod.CSV, csvGen.supports());
        assertEquals(DeliveryMethod.EMAIL, emailGen.supports());

        SummaryJob csvJob = new SummaryJob(user, from, to, DeliveryMethod.CSV);
        String key = csvGen.deliver(csvJob, data);
        verify(storage).store(eq(key), any(byte[].class));

        SummaryJob emailJob = new SummaryJob(user, from, to, DeliveryMethod.EMAIL);
        assertNull(emailGen.deliver(emailJob, data));
        verify(email).sendSummaryEmail(eq("alice@test.com"), any(), any(), any());
    }
}
