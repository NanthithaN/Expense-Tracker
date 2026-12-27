package com.expensetracker.dto;

import com.expensetracker.entity.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DtosTest {

    @Test
    void apiErrorResponseFactoryMethods() {
        ApiErrorResponse r1 = ApiErrorResponse.of(404, "Not Found", "missing", "/api/x");
        assertEquals(404, r1.status());
        assertTrue(r1.fieldErrors().isEmpty());

        ApiErrorResponse r2 = ApiErrorResponse.of(400, "Bad Request", "invalid", "/api/y", Map.of("name", "req"));
        assertEquals("req", r2.fieldErrors().get("name"));
    }

    @Test
    void allDtoRecordsStoreValues() {
        Instant now = Instant.now();
        LocalDate today = LocalDate.now();
        AuthDtos.UserInfo ui = new AuthDtos.UserInfo(1L, "A", "a@b.com", Role.USER, 2L, "Food");
        assertEquals("Food", ui.assignedCategoryName());
        assertEquals("Bearer", new AuthDtos.LoginResponse("tok", "Bearer", 10L, ui).tokenType());
        assertEquals("a@b.com", new AuthDtos.LoginRequest("a@b.com", "pw").email());
        assertEquals("A", new AuthDtos.RegisterRequest("A", "a@b.com", "pw").name());

        CategoryDtos.CategoryRequest cr = new CategoryDtos.CategoryRequest("Food", "#111111", null);
        assertEquals("Food", cr.name());
        assertEquals("Main", new CategoryDtos.CategoryResponse(1L, 1L, "Food", "#111111", null, "Main").parentName());

        RuleDtos.RuleRequest rr = new RuleDtos.RuleRequest("uber", 1L, true);
        assertTrue(rr.active());
        assertEquals("uber", new RuleDtos.RuleResponse(1L, 1L, "uber", 1L, "Travel", true).keyword());
        assertEquals("uber", new RuleDtos.RuleTestRequest("uber ride", "uber").keyword());
        assertTrue(new RuleDtos.RuleTestResponse(true, 1L, "uber", 1L, "Travel").matched());

        ExpenseDtos.ExpenseRequest er = new ExpenseDtos.ExpenseRequest("Lunch", new BigDecimal("10.00"), today, null);
        assertEquals("Lunch", er.description());
        ExpenseDtos.ExpenseResponse eres = new ExpenseDtos.ExpenseResponse(
                1L, 1L, "Lunch", new BigDecimal("10.00"), "INR", today, 2L, "Food", "#111111",
                CategorySource.RULE, 3L, true, now
        );
        assertTrue(eres.approved());
        assertTrue(new ExpenseDtos.CursorPageResponse<>(List.of(eres), "cur", true).hasNext());

        assertEquals(DeliveryMethod.CSV, new SummaryDtos.SummaryCreateRequest(today, today, DeliveryMethod.CSV).delivery());
        assertEquals(JobStatus.QUEUED, new SummaryDtos.SummaryJobResponse(
                1L, 1L, today, today, DeliveryMethod.CSV, JobStatus.QUEUED, null, null, 0, now, now, null
        ).status());
        assertEquals("a@b.com", new AdminJobDtos.AdminJobResponse(
                1L, 1L, "a@b.com", today, today, DeliveryMethod.CSV, JobStatus.FAILED, null, "err", "hist", 5, now, now, now
        ).ownerEmail());

        DashboardDtos.CategoryBreakdownItem cbi = new DashboardDtos.CategoryBreakdownItem(1L, "Food", "#111111", BigDecimal.TEN, BigDecimal.ONE, 1L);
        DashboardDtos.TopExpenseItem tei = new DashboardDtos.TopExpenseItem(1L, "Lunch", BigDecimal.TEN, today, "Lunch", "Food", "Lunch");
        DashboardDtos.DashboardSummaryResponse dsr = new DashboardDtos.DashboardSummaryResponse(
                today, today, BigDecimal.TEN, 1L, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, "LOW", "Food", List.of(cbi), List.of(tei)
        );
        assertEquals("LOW", dsr.expenseStatus());
    }
}
