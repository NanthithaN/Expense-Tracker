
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

    private final LocalDate today = LocalDate.now();
    private final Instant now = Instant.now();

    @Test
    void adminJobResponseTest() {
        AdminJobDtos.AdminJobResponse dto =
                new AdminJobDtos.AdminJobResponse(
                        1L, 2L, "admin@gmail.com",
                        today, today, DeliveryMethod.CSV,
                        JobStatus.FAILED, "file.csv",
                        "error", "error history",
                        2, now, now, now
                );

        assertEquals(1L, dto.id());
        assertEquals(2L, dto.ownerId());
        assertEquals("admin@gmail.com", dto.ownerEmail());
        assertEquals(today, dto.periodFrom());
        assertEquals(today, dto.periodTo());
        assertEquals(DeliveryMethod.CSV, dto.delivery());
        assertEquals(JobStatus.FAILED, dto.status());
        assertEquals("file.csv", dto.fileKey());
        assertEquals("error", dto.lastError());
        assertEquals("error history", dto.errorHistory());
        assertEquals(2, dto.attemptCount());
        assertEquals(now, dto.nextAttemptAt());
        assertEquals(now, dto.createdAt());
        assertEquals(now, dto.finishedAt());
    }

    @Test
    void apiErrorResponseFactoryTest() {
        ApiErrorResponse dto1 = ApiErrorResponse.of(
                404, "Not Found", "Resource not found", "/api/test"
        );

        assertNotNull(dto1.timestamp());
        assertEquals(404, dto1.status());
        assertEquals("Not Found", dto1.error());
        assertEquals("Resource not found", dto1.message());
        assertEquals("/api/test", dto1.path());
        assertTrue(dto1.fieldErrors().isEmpty());

        Map<String, String> errors = Map.of("name", "Name is required");

        ApiErrorResponse dto2 = ApiErrorResponse.of(
                400, "Bad Request", "Validation failed", "/api/test", errors
        );

        assertNotNull(dto2.timestamp());
        assertEquals(400, dto2.status());
        assertEquals("Bad Request", dto2.error());
        assertEquals("Validation failed", dto2.message());
        assertEquals("/api/test", dto2.path());
        assertEquals(errors, dto2.fieldErrors());
    }

    @Test
    void authDtosTest() {
        AuthDtos.LoginRequest login =
                new AuthDtos.LoginRequest("user@gmail.com", "password");

        assertEquals("user@gmail.com", login.email());
        assertEquals("password", login.password());

        AuthDtos.RegisterRequest register =
                new AuthDtos.RegisterRequest(
                        "User", "user@gmail.com", "password"
                );

        assertEquals("User", register.name());
        assertEquals("user@gmail.com", register.email());
        assertEquals("password", register.password());

        AuthDtos.UserInfo user =
                new AuthDtos.UserInfo(
                        1L, "User", "user@gmail.com",
                        Role.USER, 2L, "Food"
                );

        assertEquals(1L, user.id());
        assertEquals("User", user.name());
        assertEquals("user@gmail.com", user.email());
        assertEquals(Role.USER, user.role());
        assertEquals(2L, user.assignedCategoryId());
        assertEquals("Food", user.assignedCategoryName());

        AuthDtos.LoginResponse response =
                new AuthDtos.LoginResponse("token123", "Bearer", 3600000L, user);

        assertEquals("token123", response.token());
        assertEquals("Bearer", response.tokenType());
        assertEquals(3600000L, response.expiresInMs());
        assertEquals(user, response.user());
    }

    @Test
    void categoryDtosTest() {
        CategoryDtos.CategoryRequest request =
                new CategoryDtos.CategoryRequest("Food", "#2563EB", null);

        assertEquals("Food", request.name());
        assertEquals("#2563EB", request.color());
        assertNull(request.parentId());

        CategoryDtos.CategoryResponse response =
                new CategoryDtos.CategoryResponse(
                        1L, 2L, "Lunch", "#2563EB", 3L, "Food", true
                );

        assertEquals(1L, response.id());
        assertEquals(2L, response.ownerId());
        assertEquals("Lunch", response.name());
        assertEquals("#2563EB", response.color());
        assertEquals(3L, response.parentId());
        assertEquals("Food", response.parentName());
        assertTrue(response.active());
    }

    @Test
    void dashboardDtosTest() {
        DashboardDtos.CategoryBreakdownItem category =
                new DashboardDtos.CategoryBreakdownItem(
                        1L, "Food", "#2563EB",
                        new BigDecimal("500.00"),
                        new BigDecimal("25.00"), 5L
                );

        assertEquals(1L, category.categoryId());
        assertEquals("Food", category.categoryName());
        assertEquals("#2563EB", category.categoryColor());
        assertEquals(new BigDecimal("500.00"), category.totalAmount());
        assertEquals(new BigDecimal("25.00"), category.percentageShare());
        assertEquals(5L, category.expenseCount());

        DashboardDtos.TopExpenseItem topExpense =
                new DashboardDtos.TopExpenseItem(
                        1L, "Dinner", new BigDecimal("300.00"),
                        today, "Dinner", "Food", "Restaurants"
                );

        assertEquals(1L, topExpense.id());
        assertEquals("Dinner", topExpense.description());
        assertEquals(new BigDecimal("300.00"), topExpense.amount());
        assertEquals(today, topExpense.spentOn());
        assertEquals("Dinner", topExpense.categoryName());
        assertEquals("Food", topExpense.mainCategoryName());
        assertEquals("Restaurants", topExpense.subCategoryName());

        DashboardDtos.DashboardSummaryResponse summary =
                new DashboardDtos.DashboardSummaryResponse(
                        today, today,
                        new BigDecimal("1000.00"),
                        5L,
                        new BigDecimal("2000.00"),
                        new BigDecimal("1000.00"),
                        new BigDecimal("50.00"),
                        "LOW", "Food",
                        List.of(category),
                        List.of(topExpense)
                );

        assertEquals(today, summary.periodFrom());
        assertEquals(today, summary.periodTo());
        assertEquals(new BigDecimal("1000.00"), summary.totalSpending());
        assertEquals(5L, summary.totalExpenses());
        assertEquals(new BigDecimal("2000.00"), summary.totalIncome());
        assertEquals(new BigDecimal("1000.00"), summary.netSavings());
        assertEquals(new BigDecimal("50.00"), summary.savingsRate());
        assertEquals("LOW", summary.expenseStatus());
        assertEquals("Food", summary.assignedCategoryName());
        assertEquals(List.of(category), summary.categoryBreakdown());
        assertEquals(List.of(topExpense), summary.topExpenses());
    }

    @Test
    void expenseDtosTest() {
        ExpenseDtos.ExpenseRequest request =
                new ExpenseDtos.ExpenseRequest(
                        "Lunch", new BigDecimal("150.00"), today, 1L
                );

        assertEquals("Lunch", request.description());
        assertEquals(new BigDecimal("150.00"), request.amount());
        assertEquals(today, request.spentOn());
        assertEquals(1L, request.categoryId());

        ExpenseDtos.ExpenseResponse response =
                new ExpenseDtos.ExpenseResponse(
                        1L, 2L, "Lunch",
                        new BigDecimal("150.00"),
                        "INR", today, 3L, "Food",
                        "#2563EB", CategorySource.RULE,
                        4L, true, now
                );

        assertEquals(1L, response.id());
        assertEquals(2L, response.ownerId());
        assertEquals("Lunch", response.description());
        assertEquals(new BigDecimal("150.00"), response.amount());
        assertEquals("INR", response.currency());
        assertEquals(today, response.spentOn());
        assertEquals(3L, response.categoryId());
        assertEquals("Food", response.categoryName());
        assertEquals("#2563EB", response.categoryColor());
        assertEquals(CategorySource.RULE, response.setBy());
        assertEquals(4L, response.ruleId());
        assertTrue(response.approved());
        assertEquals(now, response.createdAt());

        ExpenseDtos.CursorPageResponse<ExpenseDtos.ExpenseResponse> page =
                new ExpenseDtos.CursorPageResponse<>(
                        List.of(response), "next-cursor", true
                );

        assertEquals(List.of(response), page.items());
        assertEquals("next-cursor", page.nextCursor());
        assertTrue(page.hasNext());
    }

    @Test
    void ruleDtosTest() {
        RuleDtos.RuleRequest request =
                new RuleDtos.RuleRequest("uber", 1L, true);

        assertEquals("uber", request.keyword());
        assertEquals(1L, request.categoryId());
        assertTrue(request.active());

        RuleDtos.RuleResponse response =
                new RuleDtos.RuleResponse(
                        1L, 2L, "uber", 3L, "Travel", true
                );

        assertEquals(1L, response.id());
        assertEquals(2L, response.ownerId());
        assertEquals("uber", response.keyword());
        assertEquals(3L, response.categoryId());
        assertEquals("Travel", response.categoryName());
        assertTrue(response.active());

        RuleDtos.RuleTestRequest testRequest =
                new RuleDtos.RuleTestRequest("Uber ride", "uber");

        assertEquals("Uber ride", testRequest.description());
        assertEquals("uber", testRequest.keyword());

        RuleDtos.RuleTestResponse testResponse =
                new RuleDtos.RuleTestResponse(
                        true, 1L, "uber", 3L, "Travel"
                );

        assertTrue(testResponse.matched());
        assertEquals(1L, testResponse.ruleId());
        assertEquals("uber", testResponse.matchedKeyword());
        assertEquals(3L, testResponse.categoryId());
        assertEquals("Travel", testResponse.categoryName());
    }

    @Test
    void summaryDtosTest() {
        SummaryDtos.SummaryCreateRequest request =
                new SummaryDtos.SummaryCreateRequest(
                        today, today, DeliveryMethod.CSV
                );

        assertEquals(today, request.periodFrom());
        assertEquals(today, request.periodTo());
        assertEquals(DeliveryMethod.CSV, request.delivery());

        SummaryDtos.SummaryJobResponse response =
                new SummaryDtos.SummaryJobResponse(
                        1L, 2L, today, today,
                        DeliveryMethod.CSV, JobStatus.QUEUED,
                        "summary.csv", null, 0,
                        now, now, null
                );

        assertEquals(1L, response.id());
        assertEquals(2L, response.ownerId());
        assertEquals(today, response.periodFrom());
        assertEquals(today, response.periodTo());
        assertEquals(DeliveryMethod.CSV, response.delivery());
        assertEquals(JobStatus.QUEUED, response.status());
        assertEquals("summary.csv", response.fileKey());
        assertNull(response.lastError());
        assertEquals(0, response.attemptCount());
        assertEquals(now, response.nextAttemptAt());
        assertEquals(now, response.createdAt());
        assertNull(response.finishedAt());
    }
}
