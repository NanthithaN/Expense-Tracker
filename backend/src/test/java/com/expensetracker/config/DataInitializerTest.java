
package com.expensetracker.config;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataInitializerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private DataInitializer dataInitializer;

    private static final String ADMIN_EMAIL = "admin@gmail.com";
    private static final String ADMIN_PASSWORD = "admin@123";
    private static final String ENCODED_PASSWORD = "encoded-password";

    @BeforeEach
    void setUp() {
        dataInitializer = new DataInitializer(userRepository, passwordEncoder, ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    @Test
    void testCreateAdminWhenAdminDoesNotExist() {

        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode(ADMIN_PASSWORD))
                .thenReturn(ENCODED_PASSWORD);

        dataInitializer.run();

        ArgumentCaptor<User> captor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(captor.capture());

        User savedUser = captor.getValue();

        assertNotNull(savedUser);
        assertEquals("Admin", savedUser.getName());
        assertEquals(ADMIN_EMAIL, savedUser.getEmail());
        assertEquals(ENCODED_PASSWORD, savedUser.getPassword());
        assertEquals(Role.ADMIN, savedUser.getRole());

        verify(passwordEncoder).encode(ADMIN_PASSWORD);
    }

    @Test
    void testUpdateRoleAndPasswordWhenBothAreIncorrect() {

        User existingUser = new User(
                "Admin",
                ADMIN_EMAIL,
                "old-password",
                Role.USER
        );

        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL))
                .thenReturn(Optional.of(existingUser));

        when(passwordEncoder.matches(ADMIN_PASSWORD, "old-password"))
                .thenReturn(false);

        when(passwordEncoder.encode(ADMIN_PASSWORD))
                .thenReturn(ENCODED_PASSWORD);

        dataInitializer.run();

        assertEquals(Role.ADMIN, existingUser.getRole());
        assertEquals(ENCODED_PASSWORD, existingUser.getPassword());

        verify(userRepository).save(existingUser);
        verify(passwordEncoder).encode(ADMIN_PASSWORD);
    }

    @Test
    void testUpdateOnlyRoleWhenPasswordIsCorrect() {

        User existingUser = new User(
                "Admin",
                ADMIN_EMAIL,
                "correct-password",
                Role.USER
        );

        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL))
                .thenReturn(Optional.of(existingUser));

        when(passwordEncoder.matches(ADMIN_PASSWORD, "correct-password"))
                .thenReturn(true);

        dataInitializer.run();

        assertEquals(Role.ADMIN, existingUser.getRole());
        assertEquals("correct-password", existingUser.getPassword());

        verify(userRepository).save(existingUser);
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void testUpdateOnlyPasswordWhenRoleIsAlreadyAdmin() {

        User existingUser = new User(
                "Admin",
                ADMIN_EMAIL,
                "incorrect-password",
                Role.ADMIN
        );

        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL))
                .thenReturn(Optional.of(existingUser));

        when(passwordEncoder.matches(ADMIN_PASSWORD, "incorrect-password"))
                .thenReturn(false);

        when(passwordEncoder.encode(ADMIN_PASSWORD))
                .thenReturn(ENCODED_PASSWORD);

        dataInitializer.run();

        assertEquals(Role.ADMIN, existingUser.getRole());
        assertEquals(ENCODED_PASSWORD, existingUser.getPassword());

        verify(userRepository).save(existingUser);
        verify(passwordEncoder).encode(ADMIN_PASSWORD);
    }

    @Test
    void testDoNotSaveWhenAdminIsAlreadyCorrect() {

        User existingUser = new User(
                "Admin",
                ADMIN_EMAIL,
                "correct-password",
                Role.ADMIN
        );

        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL))
                .thenReturn(Optional.of(existingUser));

        when(passwordEncoder.matches(ADMIN_PASSWORD, "correct-password"))
                .thenReturn(true);

        dataInitializer.run();

        assertEquals(Role.ADMIN, existingUser.getRole());
        assertEquals("correct-password", existingUser.getPassword());

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void testRunWithNullArguments() {

        User existingUser = new User(
                "Admin",
                ADMIN_EMAIL,
                "correct-password",
                Role.ADMIN
        );

        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL))
                .thenReturn(Optional.of(existingUser));

        when(passwordEncoder.matches(ADMIN_PASSWORD, "correct-password"))
                .thenReturn(true);

        assertDoesNotThrow(() -> dataInitializer.run((String[]) null));

        verify(userRepository, never()).save(any(User.class));
    }
}
