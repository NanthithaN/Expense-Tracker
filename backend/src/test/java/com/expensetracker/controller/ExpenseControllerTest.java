
package com.expensetracker.controller;

import com.expensetracker.dto.ExpenseDtos.ExpenseRequest;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.ExpenseService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseControllerTest {

    @Mock
    private ExpenseService expenseService;

    @InjectMocks
    private ExpenseController controller;

    private CustomUserDetails principal(Role role) {

        User user = new User("Test", "test@gmail.com", "password", role);

        ReflectionTestUtils.setField(user, "id", 1L);

        return new CustomUserDetails(user);
    }

    private ExpenseRequest request() {
        return new ExpenseRequest(
                "Lunch",
                new BigDecimal("100.00"),
                LocalDate.of(2026, 12, 27),
                null
        );
    }

    @Test
    void testCreateExpense() {

        var response = controller.create(principal(Role.USER), request());

        assertEquals(201, response.getStatusCode().value());

        verify(expenseService).create(1L, request());
    }

    @Test
    void testListExpensesForAdmin() {

        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 27);

        BigDecimal min = new BigDecimal("10");
        BigDecimal max = new BigDecimal("500");

        var response = controller.list(
                principal(Role.ADMIN),
                from,
                to,
                10L,
                "Test",
                true,
                min,
                max,
                "Lunch",
                "cursor123",
                20
        );

        assertEquals(200, response.getStatusCode().value());

        verify(expenseService).list(
                1L, true, from, to, 10L, "Test", true,
                min, max, "Lunch", "cursor123", 20
        );
    }

    @Test
    void testListExpensesForUserIgnoresApprovedFilter() {

        var response = controller.list(
                principal(Role.USER),
                null,
                null,
                null,
                null,
                true,
                null,
                null,
                null,
                null,
                20
        );

        assertEquals(200, response.getStatusCode().value());

        verify(expenseService).list(
                1L, false, null, null, null, null, null,
                null, null, null, null, 20
        );
    }

    @Test
    void testGetExpenseForAdmin() {

        var response = controller.getById(principal(Role.ADMIN), 10L);

        assertEquals(200, response.getStatusCode().value());

        verify(expenseService).getById(1L, 10L, true);
    }

    @Test
    void testGetExpenseForUser() {

        var response = controller.getById(principal(Role.USER), 10L);

        assertEquals(200, response.getStatusCode().value());

        verify(expenseService).getById(1L, 10L, false);
    }

    @Test
    void testUpdateExpenseForAdmin() {

        var response = controller.update(
                principal(Role.ADMIN), 10L, request()
        );

        assertEquals(200, response.getStatusCode().value());

        verify(expenseService).update(1L, 10L, request(), true);
    }

    @Test
    void testUpdateExpenseForUser() {

        var response = controller.update(
                principal(Role.USER), 10L, request()
        );

        assertEquals(200, response.getStatusCode().value());

        verify(expenseService).update(1L, 10L, request(), false);
    }

    @Test
    void testDeleteExpenseForAdmin() {

        var response = controller.delete(principal(Role.ADMIN), 10L);

        assertEquals(204, response.getStatusCode().value());
        assertNull(response.getBody());

        verify(expenseService).delete(1L, 10L, true);
    }

    @Test
    void testDeleteExpenseForUser() {

        var response = controller.delete(principal(Role.USER), 10L);

        assertEquals(204, response.getStatusCode().value());

        verify(expenseService).delete(1L, 10L, false);
    }

    @Test
    void testApproveExpense() {

        var response = controller.setApproved(10L, true);

        assertEquals(200, response.getStatusCode().value());

        verify(expenseService).setApproved(10L, true);
    }

    @Test
    void testRejectExpense() {

        var response = controller.setApproved(10L, false);

        assertEquals(200, response.getStatusCode().value());

        verify(expenseService).setApproved(10L, false);
    }

    @Test
    void testGetExpensePropagatesException() {

        when(expenseService.getById(1L, 99L, false))
                .thenThrow(new RuntimeException("Expense not found"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> controller.getById(principal(Role.USER), 99L)
        );

        assertEquals("Expense not found", exception.getMessage());
    }
}
