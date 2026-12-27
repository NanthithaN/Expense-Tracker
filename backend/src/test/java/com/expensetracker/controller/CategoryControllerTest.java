package com.expensetracker.controller;

import com.expensetracker.dto.CategoryDtos.CategoryRequest;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.CategoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryControllerTest {

    @Mock private CategoryService categoryService;
    @Mock private UserRepository userRepository;
    @InjectMocks private CategoryController controller;

    private CustomUserDetails principal(Role role) {
        User u = new User("T", "t@t.com", "pw", role);
        ReflectionTestUtils.setField(u, "id", 1L);
        return new CustomUserDetails(u);
    }

    @Test
    void listAndCrudOperationsWork() {
        when(categoryService.list(1L)).thenReturn(List.of());
        assertEquals(200, controller.list(principal(Role.ADMIN)).getStatusCode().value());

        User u = new User("U", "u@t.com", "pw", Role.USER);
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        assertEquals(200, controller.list(principal(Role.USER)).getStatusCode().value());

        CategoryRequest req = new CategoryRequest("Food", "#111111", null);
        assertEquals(201, controller.create(principal(Role.ADMIN), req).getStatusCode().value());
        assertEquals(200, controller.update(principal(Role.ADMIN), 1L, req).getStatusCode().value());
        doNothing().when(categoryService).delete(1L, 1L);
        assertEquals(204, controller.delete(principal(Role.ADMIN), 1L).getStatusCode().value());
        verify(categoryService).delete(1L, 1L);
    }
}
