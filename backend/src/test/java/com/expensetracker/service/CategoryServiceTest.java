package com.expensetracker.service;

import com.expensetracker.dto.CategoryDtos.CategoryRequest;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ForbiddenAccessException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.RuleRepository;
import com.expensetracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock private CategoryRepository categoryRepository;
    @Mock private UserRepository userRepository;
    @Mock private ExpenseRepository expenseRepository;
    @Mock private RuleRepository ruleRepository;
    @InjectMocks private CategoryService service;

    @Test
    void enforcesOwnershipAndMainToSubGuard() {
        User owner = new User("Admin", "a@t.com", "pw", Role.ADMIN);
        ReflectionTestUtils.setField(owner, "id", 1L);
        Category main = new Category(owner, "Food", "#111111");
        ReflectionTestUtils.setField(main, "id", 10L);

        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getOwnedCategory(1L, 99L));

        when(categoryRepository.findById(10L)).thenReturn(Optional.of(main));
        assertThrows(ForbiddenAccessException.class, () -> service.getOwnedCategory(2L, 10L));

        assertThrows(BadRequestException.class,
                () -> service.update(1L, 10L, new CategoryRequest("Food", "#111111", 10L)));

        when(userRepository.existsByAssignedCategoryId(10L)).thenReturn(true);
        assertThrows(ConflictException.class,
                () -> service.update(1L, 10L, new CategoryRequest("Food", "#111111", 20L)));

        when(expenseRepository.existsByCategoryId(10L)).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.delete(1L, 10L));
    }
}
