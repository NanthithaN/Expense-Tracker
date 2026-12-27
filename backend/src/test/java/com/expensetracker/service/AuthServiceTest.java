package com.expensetracker.service;

import com.expensetracker.dto.AuthDtos.LoginRequest;
import com.expensetracker.dto.AuthDtos.RegisterRequest;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtService jwtService;
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private AuthService authService;

    @Test
    void loginReturnsJwt() {
        User u = new User("Alice", "alice@test.com", "pw", Role.USER);
        CustomUserDetails principal = new CustomUserDetails(u);
        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        when(jwtService.generateToken(principal)).thenReturn("jwt-token");
        when(jwtService.getExpirationMs()).thenReturn(3600000L);
        when(userRepository.findById(any())).thenReturn(Optional.of(u));

        var res = authService.login(new LoginRequest("alice@test.com", "pw"));
        assertEquals("jwt-token", res.token());
        assertEquals("alice@test.com", res.user().email());
    }

    @Test
    void registerCreatesUserAndRejectsDuplicate() {
        when(userRepository.existsByEmailIgnoreCase("dup@test.com")).thenReturn(true);
        assertThrows(ConflictException.class,
                () -> authService.register(new RegisterRequest("Dup", "dup@test.com", "pw")));

        User saved = new User("New", "new@test.com", "hashed", Role.USER);
        when(userRepository.existsByEmailIgnoreCase("new@test.com")).thenReturn(false);
        when(passwordEncoder.encode("pw")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenReturn(saved);
        when(jwtService.generateToken(any())).thenReturn("tok");
        when(jwtService.getExpirationMs()).thenReturn(1000L);

        var res = authService.register(new RegisterRequest("New", "new@test.com", "pw"));
        assertEquals("tok", res.token());
        assertEquals(Role.USER, res.user().role());
    }
}
