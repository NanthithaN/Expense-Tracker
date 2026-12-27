package com.expensetracker.controller;

import com.expensetracker.dto.AuthDtos.LoginRequest;
import com.expensetracker.dto.AuthDtos.RegisterRequest;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ControllersUnitTest {

    private CustomUserDetails principal(Role role) {
        User u = new User("Test", "test@test.com", "pw", role);
        ReflectionTestUtils.setField(u, "id", 1L);
        return new CustomUserDetails(u);
    }

    @Test
    void authAndAdminJobControllersDelegateToServices() {
        AuthService authService = mock(AuthService.class);
        AuthController authController = new AuthController(authService);
        assertEquals(200, authController.login(new LoginRequest("a@b.com", "pw")).getStatusCode().value());
        assertEquals(201, authController.register(new RegisterRequest("A", "a@b.com", "pw")).getStatusCode().value());

        AdminJobService jobService = mock(AdminJobService.class);
        when(jobService.listJobs(JobStatus.FAILED)).thenReturn(List.of());
        AdminJobController jobController = new AdminJobController(jobService);
        assertEquals(200, jobController.list(JobStatus.FAILED).getStatusCode().value());
        assertEquals(200, jobController.getById(1L).getStatusCode().value());
        assertEquals(200, jobController.retry(1L).getStatusCode().value());
    }

    @Test
    void expenseRuleAndSummaryControllersDelegateToServices() {
        ExpenseService expenseService = mock(ExpenseService.class);
        ExpenseController expenseController = new ExpenseController(expenseService);
        CustomUserDetails p = principal(Role.USER);
        var expReq = new com.expensetracker.dto.ExpenseDtos.ExpenseRequest("Lunch", new BigDecimal("10.00"), LocalDate.now(), null);
        assertEquals(201, expenseController.create(p, expReq).getStatusCode().value());
        assertEquals(200, expenseController.list(p, null, null, null, null, null, null, null, null, null, 20).getStatusCode().value());
        assertEquals(200, expenseController.getById(p, 1L).getStatusCode().value());
        assertEquals(200, expenseController.update(p, 1L, expReq).getStatusCode().value());
        assertEquals(204, expenseController.delete(p, 1L).getStatusCode().value());
        assertEquals(200, expenseController.setApproved(1L, true).getStatusCode().value());

        RuleService ruleService = mock(RuleService.class);
        RuleController ruleController = new RuleController(ruleService);
        var ruleReq = new com.expensetracker.dto.RuleDtos.RuleRequest("lunch", 1L, true);
        assertEquals(200, ruleController.list(p).getStatusCode().value());
        assertEquals(201, ruleController.create(p, ruleReq).getStatusCode().value());
        assertEquals(200, ruleController.update(p, 1L, ruleReq).getStatusCode().value());
        assertEquals(204, ruleController.delete(p, 1L).getStatusCode().value());
        assertEquals(200, ruleController.testRule(p, new com.expensetracker.dto.RuleDtos.RuleTestRequest("lunch", null)).getStatusCode().value());

        SummaryService summaryService = mock(SummaryService.class);
        when(summaryService.downloadCsv(1L, 1L)).thenReturn(new byte[]{1, 2});
        SummaryController summaryController = new SummaryController(summaryService);
        var sumReq = new com.expensetracker.dto.SummaryDtos.SummaryCreateRequest(LocalDate.now(), LocalDate.now(), DeliveryMethod.CSV);
        assertEquals(202, summaryController.create(p, sumReq).getStatusCode().value());
        assertEquals(200, summaryController.list(p).getStatusCode().value());
        assertEquals(200, summaryController.getById(p, 1L).getStatusCode().value());
        assertEquals(200, summaryController.download(p, 1L).getStatusCode().value());
    }
}
