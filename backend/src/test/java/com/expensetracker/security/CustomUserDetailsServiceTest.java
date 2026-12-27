package com.expensetracker.security;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomUserDetailsServiceTest {

    private UserRepository userRepository;
    private CustomUserDetailsService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        service = new CustomUserDetailsService(userRepository);
    }

    @Test
    void loadUserByUsernameSuccessTest() {
        User user = new User(
                "Test User",
                "test@gmail.com",
                "password123",
                Role.USER
        );

        when(userRepository.findByEmailIgnoreCase("test@gmail.com"))
                .thenReturn(Optional.of(user));

        UserDetails result =
                service.loadUserByUsername("test@gmail.com");

        assertNotNull(result);
        assertInstanceOf(CustomUserDetails.class, result);
        assertEquals("test@gmail.com", result.getUsername());
        assertEquals("password123", result.getPassword());

        verify(userRepository).findByEmailIgnoreCase("test@gmail.com");
    }

    @Test
    void loadUserByUsernameNotFoundTest() {
        when(userRepository.findByEmailIgnoreCase("missing@gmail.com"))
                .thenReturn(Optional.empty());

        UsernameNotFoundException exception =
                assertThrows(
                        UsernameNotFoundException.class,
                        () -> service.loadUserByUsername("missing@gmail.com")
                );

        assertEquals("User not found", exception.getMessage());

        verify(userRepository).findByEmailIgnoreCase("missing@gmail.com");
    }
}