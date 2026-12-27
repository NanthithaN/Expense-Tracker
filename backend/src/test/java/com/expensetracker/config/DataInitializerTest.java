package com.expensetracker.config;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataInitializerTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private DataInitializer initializer;

    @Test
    void createsAdminWhenMissing() {
        when(userRepository.findByEmailIgnoreCase("admin@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("admin@123")).thenReturn("hashed");

        initializer.run();

        verify(userRepository).save(any(User.class));
    }

    @Test
    void updatesRoleAndPasswordWhenExistingAdminDiffers() {
        User existing = new User("Admin", "admin@gmail.com", "oldHash", Role.USER);
        when(userRepository.findByEmailIgnoreCase("admin@gmail.com")).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("admin@123", "oldHash")).thenReturn(false);
        when(passwordEncoder.encode("admin@123")).thenReturn("newHash");

        initializer.run();

        assertEquals(Role.ADMIN, existing.getRole());
        assertEquals("newHash", existing.getPassword());
        verify(userRepository).save(existing);
    }

    @Test
    void skipsSaveWhenExistingAdminMatches() {
        User existing = new User("Admin", "admin@gmail.com", "goodHash", Role.ADMIN);
        when(userRepository.findByEmailIgnoreCase("admin@gmail.com")).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("admin@123", "goodHash")).thenReturn(true);

        initializer.run();

        verify(userRepository, never()).save(any());
    }
}
