
package com.expensetracker.controller;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.SummaryCalculator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    @Mock
    private SummaryCalculator summaryCalculator;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private DashboardController controller;

    private CustomUserDetails createPrincipal(Role role) {

        User user = new User("Test", "test@gmail.com", "password", role);

        ReflectionTestUtils.setField(user, "id", 1L);

        return new CustomUserDetails(user);
    }

    @Test
    void testAdminDashboardWithDates() {

        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 26);

        var response = controller.getDashboard(
                createPrincipal(Role.ADMIN), from, to
        );

        assertEquals(200, response.getStatusCode().value());

        verify(summaryCalculator).toGlobalDashboardResponse(from, to);
        verifyNoInteractions(userRepository);
    }

    @Test
    void testUserDashboardWithoutAssignedCategory() {

        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 26);

        User user = new User("Test", "test@gmail.com", "password", Role.USER);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        var response = controller.getDashboard(
                createPrincipal(Role.USER), from, to
        );

        assertEquals(200, response.getStatusCode().value());

        verify(summaryCalculator).toDashboardResponse(1L, from, to);
    }

    @Test
    void testUserDashboardWhenUserDoesNotExist() {

        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 26);

        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        var response = controller.getDashboard(
                createPrincipal(Role.USER), from, to
        );

        assertEquals(200, response.getStatusCode().value());

        verify(summaryCalculator).toDashboardResponse(1L, from, to);
    }

    @Test
    void testUserDashboardWithAssignedCategory() {

        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 26);

        User user = new User("Test", "test@gmail.com", "password", Role.USER);

        Category category = new Category(user, "Food", "#123456");

        ReflectionTestUtils.setField(category, "id", 10L);

        user.setAssignedCategory(category);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        var response = controller.getDashboard(
                createPrincipal(Role.USER), from, to
        );

        assertEquals(200, response.getStatusCode().value());

        verify(summaryCalculator).toCategoryDashboardResponse(
                10L, "Food", from, to
        );

        verify(summaryCalculator, never())
                .toDashboardResponse(anyLong(), any(), any());
    }

    @Test
    void testDashboardWithMissingDates() {

        LocalDate today = LocalDate.now();
        LocalDate firstDay = today.withDayOfMonth(1);

        var response = controller.getDashboard(
                createPrincipal(Role.ADMIN), null, null
        );

        assertEquals(200, response.getStatusCode().value());

        verify(summaryCalculator)
                .toGlobalDashboardResponse(firstDay, today);
    }

    @Test
    void testDashboardWithOnlyFromDate() {

        LocalDate from = LocalDate.of(2026, 12, 10);

        var response = controller.getDashboard(
                createPrincipal(Role.ADMIN), from, null
        );

        assertEquals(200, response.getStatusCode().value());

        verify(summaryCalculator).toGlobalDashboardResponse(
                from, LocalDate.now()
        );
    }

    @Test
    void testDashboardWithOnlyToDate() {

        LocalDate to = LocalDate.of(2026, 12, 20);

        var response = controller.getDashboard(
                createPrincipal(Role.ADMIN), null, to
        );

        assertEquals(200, response.getStatusCode().value());

        verify(summaryCalculator).toGlobalDashboardResponse(
                to.withDayOfMonth(1), to
        );
    }

    @Test
    void testDashboardWithInvalidDateRange() {

        LocalDate from = LocalDate.of(2026, 12, 26);
        LocalDate to = LocalDate.of(2026, 12, 1);

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> controller.getDashboard(
                        createPrincipal(Role.ADMIN), from, to
                )
        );

        assertEquals(
                "fromDate must be on or before toDate",
                exception.getMessage()
        );

        verifyNoInteractions(summaryCalculator);
    }
}
