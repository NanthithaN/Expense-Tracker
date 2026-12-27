
package com.expensetracker.service;

import com.expensetracker.dto.AuthDtos.LoginRequest;
import com.expensetracker.dto.AuthDtos.LoginResponse;
import com.expensetracker.dto.AuthDtos.RegisterRequest;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private Authentication authentication;

    @Mock
    private CustomUserDetails principal;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                authenticationManager,
                jwtService,
                userRepository,
                passwordEncoder
        );
    }

    private void preparePrincipal() {
        when(principal.getId()).thenReturn(1L);
        when(principal.getName()).thenReturn("Test User");
        when(principal.getEmail()).thenReturn("test@gmail.com");
        when(principal.getRole()).thenReturn(Role.USER);
    }

    private void prepareAuthentication() {
        when(authentication.getPrincipal()).thenReturn(principal);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);

        when(jwtService.generateToken(principal))
                .thenReturn("test-jwt-token");

        when(jwtService.getExpirationMs()).thenReturn(3600000L);
    }

    // 1. Successful login with assigned category
    @Test
    void loginWithAssignedCategoryTest() {
        preparePrincipal();
        prepareAuthentication();

        Category category = mock(Category.class);
        when(category.getId()).thenReturn(10L);
        when(category.getName()).thenReturn("Food");

        User user = mock(User.class);
        when(user.getAssignedCategory()).thenReturn(category);

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        LoginRequest request =
                new LoginRequest(" TEST@GMAIL.COM ", "password123");

        LoginResponse response = authService.login(request);

        assertNotNull(response);

        verify(authenticationManager).authenticate(
                argThat(token ->
                        token.getPrincipal().equals("test@gmail.com")
                                && token.getCredentials().equals("password123")
                )
        );

        verify(jwtService).generateToken(principal);
        verify(jwtService).getExpirationMs();
        verify(userRepository).findById(1L);
    }

    // 2. Successful login without an assigned category
    @Test
    void loginWithoutAssignedCategoryTest() {
        preparePrincipal();
        prepareAuthentication();

        User user = mock(User.class);
        when(user.getAssignedCategory()).thenReturn(null);

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        LoginRequest request =
                new LoginRequest("test@gmail.com", "password123");

        LoginResponse response = authService.login(request);

        assertNotNull(response);

        verify(userRepository).findById(1L);
        verify(jwtService).generateToken(principal);
    }

    // 3. Login when user is not found after authentication
    @Test
    void loginWhenUserRecordNotFoundTest() {
        preparePrincipal();
        prepareAuthentication();

        when(userRepository.findById(1L))
                .thenReturn(Optional.empty());

        LoginRequest request =
                new LoginRequest("test@gmail.com", "password123");

        LoginResponse response = authService.login(request);

        assertNotNull(response);

        verify(userRepository).findById(1L);
        verify(jwtService).generateToken(principal);
    }

    // 4. Register a new user successfully
    @Test
    void registerSuccessTest() {
        RegisterRequest request = new RegisterRequest(
                " Test User ",
                " TEST@GMAIL.COM ",
                "password123"
        );

        User savedUser = mock(User.class);

        when(userRepository.existsByEmailIgnoreCase("test@gmail.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("password123"))
                .thenReturn("encoded-password");

        when(userRepository.save(any(User.class)))
                .thenReturn(savedUser);

        when(savedUser.getId()).thenReturn(1L);
        when(savedUser.getName()).thenReturn("Test User");
        when(savedUser.getEmail()).thenReturn("test@gmail.com");
        when(savedUser.getPassword()).thenReturn("encoded-password");
        when(savedUser.getRole()).thenReturn(Role.USER);

        when(jwtService.generateToken(any(CustomUserDetails.class)))
                .thenReturn("registered-jwt-token");

        when(jwtService.getExpirationMs()).thenReturn(3600000L);

        LoginResponse response = authService.register(request);

        assertNotNull(response);

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(userCaptor.capture());

        User registeredUser = userCaptor.getValue();

        assertEquals("Test User", registeredUser.getName());
        assertEquals("test@gmail.com", registeredUser.getEmail());
        assertEquals("encoded-password", registeredUser.getPassword());
        assertEquals(Role.USER, registeredUser.getRole());

        verify(userRepository).existsByEmailIgnoreCase("test@gmail.com");
        verify(passwordEncoder).encode("password123");
        verify(jwtService).generateToken(any(CustomUserDetails.class));
        verify(jwtService).getExpirationMs();
    }

    // 5. Reject registration when email already exists
    @Test
    void registerDuplicateEmailTest() {
        RegisterRequest request = new RegisterRequest(
                "Test User",
                "TEST@GMAIL.COM",
                "password123"
        );

        when(userRepository.existsByEmailIgnoreCase("test@gmail.com"))
                .thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> authService.register(request)
        );

        verify(userRepository).existsByEmailIgnoreCase("test@gmail.com");

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
        verify(jwtService, never()).generateToken(any(CustomUserDetails.class));
    }

    // 6. Verify email normalization during registration
    @Test
    void registerNormalizesEmailTest() {
        RegisterRequest request = new RegisterRequest(
                "User",
                "  USER@EXAMPLE.COM  ",
                "password123"
        );

        User savedUser = mock(User.class);

        when(userRepository.existsByEmailIgnoreCase("user@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("password123"))
                .thenReturn("encoded");

        when(userRepository.save(any(User.class)))
                .thenReturn(savedUser);

        when(savedUser.getId()).thenReturn(2L);
        when(savedUser.getName()).thenReturn("User");
        when(savedUser.getEmail()).thenReturn("user@example.com");
        when(savedUser.getPassword()).thenReturn("encoded");
        when(savedUser.getRole()).thenReturn(Role.USER);

        when(jwtService.generateToken(any(CustomUserDetails.class)))
                .thenReturn("jwt-token");

        when(jwtService.getExpirationMs()).thenReturn(3600000L);

        LoginResponse response = authService.register(request);

        assertNotNull(response);

        verify(userRepository).existsByEmailIgnoreCase("user@example.com");

        ArgumentCaptor<User> captor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(captor.capture());

        assertEquals("user@example.com", captor.getValue().getEmail());
    }

    // 7. Verify password is encoded before saving
    @Test
    void registerEncodesPasswordTest() {
        RegisterRequest request = new RegisterRequest(
                "Test User",
                "test@gmail.com",
                "plain-password"
        );

        User savedUser = mock(User.class);

        when(userRepository.existsByEmailIgnoreCase("test@gmail.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("plain-password"))
                .thenReturn("hashed-password");

        when(userRepository.save(any(User.class)))
                .thenReturn(savedUser);

        when(savedUser.getId()).thenReturn(3L);
        when(savedUser.getName()).thenReturn("Test User");
        when(savedUser.getEmail()).thenReturn("test@gmail.com");
        when(savedUser.getPassword()).thenReturn("hashed-password");
        when(savedUser.getRole()).thenReturn(Role.USER);

        when(jwtService.generateToken(any(CustomUserDetails.class)))
                .thenReturn("jwt-token");

        when(jwtService.getExpirationMs()).thenReturn(3600000L);

        authService.register(request);

        ArgumentCaptor<User> captor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(captor.capture());

        assertEquals("hashed-password", captor.getValue().getPassword());

        verify(passwordEncoder).encode("plain-password");
    }
}
