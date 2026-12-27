
package com.expensetracker.controller;

import com.expensetracker.dto.AuthDtos.LoginRequest;
import com.expensetracker.dto.AuthDtos.LoginResponse;
import com.expensetracker.dto.AuthDtos.RegisterRequest;
import com.expensetracker.service.AuthService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController controller;

    @Test
    void testLoginSuccess() {

        LoginRequest request = new LoginRequest("test@gmail.com", "password");

        LoginResponse response = mock(LoginResponse.class);

        when(authService.login(request)).thenReturn(response);

        var result = controller.login(request);

        assertEquals(200, result.getStatusCode().value());
        assertSame(response, result.getBody());

        verify(authService).login(request);
    }

    @Test
    void testRegisterSuccess() {

        RegisterRequest request =
                new RegisterRequest("Test User", "test@gmail.com", "password");

        LoginResponse response = mock(LoginResponse.class);

        when(authService.register(request)).thenReturn(response);

        var result = controller.register(request);

        assertEquals(201, result.getStatusCode().value());
        assertSame(response, result.getBody());

        verify(authService).register(request);
    }

    @Test
    void testLoginServiceException() {

        LoginRequest request = new LoginRequest("test@gmail.com", "wrong");

        when(authService.login(request))
                .thenThrow(new RuntimeException("Invalid credentials"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> controller.login(request)
        );

        assertEquals("Invalid credentials", exception.getMessage());
    }

    @Test
    void testRegisterServiceException() {

        RegisterRequest request =
                new RegisterRequest("Test", "test@gmail.com", "password");

        when(authService.register(request))
                .thenThrow(new RuntimeException("Registration failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> controller.register(request)
        );

        assertEquals("Registration failed", exception.getMessage());
    }
}
