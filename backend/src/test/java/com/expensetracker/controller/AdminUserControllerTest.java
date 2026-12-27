
package com.expensetracker.controller;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserControllerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AdminUserController controller;

    private CustomUserDetails principal() {

        User user = new User(
                "Admin",
                "admin@gmail.com",
                "password",
                Role.ADMIN
        );

        ReflectionTestUtils.setField(user, "id", 1L);

        return new CustomUserDetails(user);
    }

    private User createUser(Long id, String name, String email, Role role) {

        User user = new User(name, email, "encoded", role);

        ReflectionTestUtils.setField(user, "id", id);

        return user;
    }

    private Category createCategory(Long id, String name) {

        User owner = createUser(
                1L, "Admin", "admin@gmail.com", Role.ADMIN
        );

        Category category = new Category(owner, name, "#123456");

        ReflectionTestUtils.setField(category, "id", id);

        return category;
    }

    @Test
    void testListUsersWithoutAssignedCategory() {

        User user = createUser(
                2L, "Test", "test@gmail.com", Role.USER
        );

        when(userRepository.findAll()).thenReturn(List.of(user));

        var response = controller.listUsers();

        assertEquals(200, response.getStatusCode().value());
        assertEquals(1, response.getBody().size());

        var result = response.getBody().get(0);

        assertEquals(2L, result.id());
        assertEquals("Test", result.name());
        assertEquals("test@gmail.com", result.email());
        assertEquals(Role.USER, result.role());
        assertNull(result.assignedCategoryId());
        assertNull(result.assignedCategoryName());
        assertNotNull(result.createdAt());
    }

    @Test
    void testListUsersWithAssignedCategory() {

        User user = createUser(
                2L, "Test", "test@gmail.com", Role.USER
        );

        Category category = createCategory(10L, "Food");

        user.setAssignedCategory(category);

        when(userRepository.findAll()).thenReturn(List.of(user));

        var response = controller.listUsers();

        assertEquals(200, response.getStatusCode().value());

        var result = response.getBody().get(0);

        assertEquals(10L, result.assignedCategoryId());
        assertEquals("Food", result.assignedCategoryName());
    }

    @Test
    void testListUsersWhenEmpty() {

        when(userRepository.findAll()).thenReturn(List.of());

        var response = controller.listUsers();

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
    }

    @Test
    void testCreateUserWithDefaultRole() {

        var request = new AdminUserController.CreateUserRequest(
                " Test User ",
                " TEST@GMAIL.COM ",
                "password",
                null,
                null
        );

        when(userRepository.existsByEmailIgnoreCase("test@gmail.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("password"))
                .thenReturn("encoded-password");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.createUser(request);

        assertEquals(201, response.getStatusCode().value());

        assertEquals("Test User", response.getBody().name());
        assertEquals("test@gmail.com", response.getBody().email());
        assertEquals(Role.USER, response.getBody().role());

        verify(passwordEncoder).encode("password");
        verify(userRepository).save(any(User.class));
    }

    @Test
    void testCreateUserWithExplicitRole() {

        var request = new AdminUserController.CreateUserRequest(
                "Admin User",
                "admin2@gmail.com",
                "password",
                Role.ADMIN,
                null
        );

        when(userRepository.existsByEmailIgnoreCase("admin2@gmail.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("password"))
                .thenReturn("encoded-password");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.createUser(request);

        assertEquals(201, response.getStatusCode().value());
        assertEquals(Role.ADMIN, response.getBody().role());
    }

    @Test
    void testCreateUserWithDuplicateEmail() {

        var request = new AdminUserController.CreateUserRequest(
                "Test",
                "test@gmail.com",
                "password",
                Role.USER,
                null
        );

        when(userRepository.existsByEmailIgnoreCase("test@gmail.com"))
                .thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> controller.createUser(request)
        );

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void testCreateUserWithMainCategory() {

        Category category = createCategory(10L, "Food");

        var request = new AdminUserController.CreateUserRequest(
                "Test",
                "test@gmail.com",
                "password",
                Role.USER,
                10L
        );

        when(userRepository.existsByEmailIgnoreCase("test@gmail.com"))
                .thenReturn(false);

        when(categoryRepository.findById(10L))
                .thenReturn(Optional.of(category));

        when(passwordEncoder.encode("password"))
                .thenReturn("encoded");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.createUser(request);

        assertEquals(201, response.getStatusCode().value());
        assertEquals(10L, response.getBody().assignedCategoryId());
        assertEquals("Food", response.getBody().assignedCategoryName());
    }

    @Test
    void testCreateUserWithMissingCategory() {

        var request = new AdminUserController.CreateUserRequest(
                "Test",
                "test@gmail.com",
                "password",
                Role.USER,
                99L
        );

        when(userRepository.existsByEmailIgnoreCase("test@gmail.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("password"))
                .thenReturn("encoded");

        when(categoryRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.createUser(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void testCreateUserWithSubCategory() {

        Category parent = createCategory(10L, "Food");

        Category subCategory = createCategory(11L, "Lunch");

        subCategory.setParent(parent);

        var request = new AdminUserController.CreateUserRequest(
                "Test",
                "test@gmail.com",
                "password",
                Role.USER,
                11L
        );

        when(userRepository.existsByEmailIgnoreCase("test@gmail.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("password"))
                .thenReturn("encoded");

        when(categoryRepository.findById(11L))
                .thenReturn(Optional.of(subCategory));

        assertThrows(
                BadRequestException.class,
                () -> controller.createUser(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void testUpdateUserNameAndRole() {

        User user = createUser(
                2L, "Old Name", "test@gmail.com", Role.USER
        );

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user));

        when(userRepository.save(user)).thenReturn(user);

        var request = new AdminUserController.UpdateUserRequest(
                " New Name ",
                Role.ADMIN,
                null
        );

        var response = controller.updateUser(2L, request);

        assertEquals(200, response.getStatusCode().value());

        assertEquals("New Name", user.getName());
        assertEquals(Role.ADMIN, user.getRole());
        assertNull(user.getAssignedCategory());
    }

    @Test
    void testUpdateUserWithNullNameAndRole() {

        User user = createUser(
                2L, "Original", "test@gmail.com", Role.USER
        );

        Category category = createCategory(10L, "Food");

        user.setAssignedCategory(category);

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user));

        when(userRepository.save(user)).thenReturn(user);

        var request = new AdminUserController.UpdateUserRequest(
                null, null, null
        );

        var response = controller.updateUser(2L, request);

        assertEquals(200, response.getStatusCode().value());

        assertEquals("Original", user.getName());
        assertEquals(Role.USER, user.getRole());

        // Null category ID clears the previous assignment.
        assertNull(user.getAssignedCategory());
    }

    @Test
    void testUpdateUserWithBlankName() {

        User user = createUser(
                2L, "Original", "test@gmail.com", Role.USER
        );

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user));

        when(userRepository.save(user)).thenReturn(user);

        var request = new AdminUserController.UpdateUserRequest(
                "   ", null, null
        );

        controller.updateUser(2L, request);

        assertEquals("Original", user.getName());
    }

    @Test
    void testUpdateUserWithMainCategory() {

        User user = createUser(
                2L, "Test", "test@gmail.com", Role.USER
        );

        Category category = createCategory(10L, "Food");

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user));

        when(categoryRepository.findById(10L))
                .thenReturn(Optional.of(category));

        when(userRepository.save(user)).thenReturn(user);

        var request = new AdminUserController.UpdateUserRequest(
                null, null, 10L
        );

        var response = controller.updateUser(2L, request);

        assertEquals(200, response.getStatusCode().value());
        assertSame(category, user.getAssignedCategory());
    }

    @Test
    void testUpdateUserWithMissingCategory() {

        User user = createUser(
                2L, "Test", "test@gmail.com", Role.USER
        );

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user));

        when(categoryRepository.findById(99L))
                .thenReturn(Optional.empty());

        var request = new AdminUserController.UpdateUserRequest(
                null, null, 99L
        );

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.updateUser(2L, request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void testUpdateUserWithSubCategory() {

        User user = createUser(
                2L, "Test", "test@gmail.com", Role.USER
        );

        Category parent = createCategory(10L, "Food");

        Category subCategory = createCategory(11L, "Lunch");

        subCategory.setParent(parent);

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user));

        when(categoryRepository.findById(11L))
                .thenReturn(Optional.of(subCategory));

        var request = new AdminUserController.UpdateUserRequest(
                null, null, 11L
        );

        assertThrows(
                BadRequestException.class,
                () -> controller.updateUser(2L, request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void testUpdateNonExistingUser() {

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        var request = new AdminUserController.UpdateUserRequest(
                "Test", Role.USER, null
        );

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.updateUser(99L, request)
        );
    }

    @Test
    void testDeleteOwnAccount() {

        assertThrows(
                BadRequestException.class,
                () -> controller.deleteUser(principal(), 1L)
        );

        verify(userRepository, never()).delete(any(User.class));
    }

    @Test
    void testDeleteNonExistingUser() {

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.deleteUser(principal(), 99L)
        );
    }

    @Test
    void testDeleteUserWithoutAssignedCategory() {

        User user = createUser(
                2L, "Test", "test@gmail.com", Role.USER
        );

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user));

        var response = controller.deleteUser(principal(), 2L);

        assertEquals(204, response.getStatusCode().value());

        verify(userRepository).delete(user);
        verify(userRepository, never())
                .existsByAssignedCategoryIdAndIdNot(anyLong(), anyLong());
    }

    @Test
    void testDeleteUserWithAssignedCategoryAndOtherUserExists() {

        User user = createUser(
                2L, "Test", "test@gmail.com", Role.USER
        );

        Category category = createCategory(10L, "Food");

        user.setAssignedCategory(category);

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByAssignedCategoryIdAndIdNot(10L, 2L))
                .thenReturn(true);

        var response = controller.deleteUser(principal(), 2L);

        assertEquals(204, response.getStatusCode().value());

        verify(userRepository).delete(user);
    }

    @Test
    void testDeleteUserWithAssignedCategoryAndNoOtherUser() {

        User user = createUser(
                2L, "Test", "test@gmail.com", Role.USER
        );

        Category category = createCategory(10L, "Food");

        user.setAssignedCategory(category);

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByAssignedCategoryIdAndIdNot(10L, 2L))
                .thenReturn(false);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> controller.deleteUser(principal(), 2L)
        );

        assertTrue(exception.getMessage().contains("Food"));

        verify(userRepository, never()).delete(any(User.class));
    }
}
