
package com.expensetracker.controller;

import com.expensetracker.dto.CategoryDtos.CategoryRequest;
import com.expensetracker.entity.Category;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryControllerTest {

    @Mock
    private CategoryService categoryService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CategoryController controller;

    private CustomUserDetails createPrincipal(Role role) {

        User user = new User("Test", "test@gmail.com", "password", role);

        ReflectionTestUtils.setField(user, "id", 1L);

        return new CustomUserDetails(user);
    }

    @Test
    void testListForAdmin() {

        CustomUserDetails principal = createPrincipal(Role.ADMIN);

        when(categoryService.list(1L)).thenReturn(List.of());

        var response = controller.list(principal);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(categoryService).list(1L);
        verifyNoInteractions(userRepository);
    }

    @Test
    void testListForUserWithAssignedCategory() {

        CustomUserDetails principal = createPrincipal(Role.USER);

        User user = new User("Test", "test@gmail.com", "password", Role.USER);

        Category category = new Category(user, "Food", "#123456");

        ReflectionTestUtils.setField(category, "id", 10L);

        user.setAssignedCategory(category);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        when(categoryService.listSubCategories(10L)).thenReturn(List.of());

        var response = controller.list(principal);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());

        verify(categoryService).listSubCategories(10L);
        verify(categoryService, never()).list(anyLong());
    }

    @Test
    void testListForUserWithoutAssignedCategory() {

        CustomUserDetails principal = createPrincipal(Role.USER);

        User user = new User("Test", "test@gmail.com", "password", Role.USER);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        var response = controller.list(principal);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(categoryService, never()).listSubCategories(anyLong());
    }

    @Test
    void testListWhenUserDoesNotExist() {

        CustomUserDetails principal = createPrincipal(Role.USER);

        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        var response = controller.list(principal);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(categoryService, never()).listSubCategories(anyLong());
    }

    @Test
    void testCreateCategory() {

        CustomUserDetails principal = createPrincipal(Role.ADMIN);

        CategoryRequest request =
                new CategoryRequest("Food", "#123456", null);

        var response = controller.create(principal, request);

        assertEquals(201, response.getStatusCode().value());

        verify(categoryService).create(1L, request);
    }

    @Test
    void testUpdateCategory() {

        CustomUserDetails principal = createPrincipal(Role.ADMIN);

        CategoryRequest request =
                new CategoryRequest("Food", "#123456", null);

        var response = controller.update(principal, 10L, request);

        assertEquals(200, response.getStatusCode().value());

        verify(categoryService).update(1L, 10L, request);
    }

    @Test
    void testDeleteCategory() {

        CustomUserDetails principal = createPrincipal(Role.ADMIN);

        var response = controller.delete(principal, 10L);

        assertEquals(204, response.getStatusCode().value());
        assertNull(response.getBody());

        verify(categoryService).delete(1L, 10L);
    }

    @Test
    void testCreateCategoryPropagatesException() {

        CustomUserDetails principal = createPrincipal(Role.ADMIN);

        CategoryRequest request =
                new CategoryRequest("Food", "#123456", null);

        doThrow(new RuntimeException("Category creation failed"))
                .when(categoryService).create(1L, request);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> controller.create(principal, request)
        );

        assertEquals("Category creation failed", exception.getMessage());
    }
}
