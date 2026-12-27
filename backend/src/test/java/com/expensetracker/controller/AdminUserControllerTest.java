package com.expensetracker.controller;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserControllerTest {

    @Mock private UserRepository userRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private AdminUserController controller;

    private CustomUserDetails adminPrincipal() {
        User u = new User("Admin", "admin@gmail.com", "pw", Role.ADMIN);
        ReflectionTestUtils.setField(u, "id", 1L);
        return new CustomUserDetails(u);
    }

    @Test
    void crudAndGuardsWork() {
        User u = new User("Alice", "a@t.com", "pw", Role.USER);
        ReflectionTestUtils.setField(u, "id", 2L);
        when(userRepository.findAll()).thenReturn(List.of(u));
        assertEquals(200, controller.listUsers().getStatusCode().value());

        when(userRepository.existsByEmailIgnoreCase("a@t.com")).thenReturn(true);
        assertThrows(ConflictException.class,
                () -> controller.createUser(new AdminUserController.CreateUserRequest("Alice", "a@t.com", "pw", Role.USER, null)));

        assertThrows(BadRequestException.class, () -> controller.deleteUser(adminPrincipal(), 1L));

        Category main = new Category(u, "Food", "#111111");
        ReflectionTestUtils.setField(main, "id", 10L);
        u.setAssignedCategory(main);
        when(userRepository.findById(2L)).thenReturn(Optional.of(u));
        when(userRepository.existsByAssignedCategoryIdAndIdNot(10L, 2L)).thenReturn(false);
        assertThrows(ConflictException.class, () -> controller.deleteUser(adminPrincipal(), 2L));

        when(userRepository.existsByAssignedCategoryIdAndIdNot(10L, 2L)).thenReturn(true);
        doNothing().when(userRepository).delete(u);
        assertEquals(204, controller.deleteUser(adminPrincipal(), 2L).getStatusCode().value());
        verify(userRepository).delete(u);
    }
}
