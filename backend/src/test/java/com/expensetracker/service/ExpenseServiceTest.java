package com.expensetracker.service;

import com.expensetracker.dto.ExpenseDtos.ExpenseRequest;
import com.expensetracker.entity.*;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ForbiddenAccessException;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.RuleRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.strategy.CategorizationResult;
import com.expensetracker.strategy.CategorizationStrategy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock private ExpenseRepository expenseRepository;
    @Mock private CategoryService categoryService;
    @Mock private CategoryRepository categoryRepository;
    @Mock private RuleRepository ruleRepository;
    @Mock private UserRepository userRepository;
    @Mock private CategorizationStrategy strategy;
    @InjectMocks private ExpenseService service;

    @Test
    void createMatchesRulesAndEnforcesApprovalAndOwnershipGuards() {
        User owner = new User("A", "a@t.com", "pw", Role.USER);
        ReflectionTestUtils.setField(owner, "id", 1L);
        Category food = new Category(owner, "Food", "#111111");
        ReflectionTestUtils.setField(food, "id", 10L);
        owner.setAssignedCategory(food);

        when(userRepository.getReferenceById(1L)).thenReturn(owner);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of());
        when(strategy.match(any(), any())).thenReturn(CategorizationResult.noMatch());
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> inv.getArgument(0));

        var created = service.create(1L, new ExpenseRequest("Unknown item", new BigDecimal("50.00"), LocalDate.now(), null));
        assertNull(created.categoryId());

        Expense approvedExp = new Expense(owner, "Meal", new BigDecimal("100.00"), LocalDate.now(), food, CategorySource.USER, null);
        approvedExp.setApproved(true);
        when(expenseRepository.findByIdWithCategory(5L)).thenReturn(Optional.of(approvedExp));

        assertThrows(ForbiddenAccessException.class, () -> service.getById(2L, 5L, false));
        assertThrows(ConflictException.class, () -> service.delete(1L, 5L, false));
        assertThrows(ConflictException.class, () -> service.update(1L, 5L,
                new ExpenseRequest("Meal", new BigDecimal("100.00"), LocalDate.now(), null), false));

        doNothing().when(expenseRepository).delete(approvedExp);
        service.delete(99L, 5L, true);
        verify(expenseRepository).delete(approvedExp);
    }
}
