package com.expensetracker.controller;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    @Mock private SummaryCalculator summaryCalculator;
    @Mock private UserRepository userRepository;
    @InjectMocks private DashboardController controller;

    private CustomUserDetails principal(Role role) {
        User u = new User("T", "t@t.com", "pw", role);
        ReflectionTestUtils.setField(u, "id", 1L);
        return new CustomUserDetails(u);
    }

    @Test
    void dispatchesByRoleAndValidatesDateRange() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 26);

        assertThrows(BadRequestException.class, () -> controller.getDashboard(principal(Role.USER), to, from));

        assertEquals(200, controller.getDashboard(principal(Role.ADMIN), from, to).getStatusCode().value());
        verify(summaryCalculator).toGlobalDashboardResponse(from, to);

        when(userRepository.findById(1L)).thenReturn(Optional.of(new User("U", "u@t.com", "pw", Role.USER)));
        assertEquals(200, controller.getDashboard(principal(Role.USER), from, to).getStatusCode().value());
        verify(summaryCalculator).toDashboardResponse(1L, from, to);
    }
}
