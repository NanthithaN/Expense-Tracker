package com.expensetracker.controller;

import com.expensetracker.dto.AuthDtos.LoginRequest;
import com.expensetracker.dto.AuthDtos.RegisterRequest;
import com.expensetracker.service.AuthService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock private AuthService authService;
    @InjectMocks private AuthController authController;

    @BeforeAll
    static void beforeAll() {}

    @AfterAll
    static void afterAll() {}

    @BeforeEach
    void setUp() {}

    @AfterEach
    void tearDown() {}

    @Test
    void loginAndRegisterReturnExpectedStatuses() {
        assertEquals(200, authController.login(new LoginRequest("a@b.com", "pw")).getStatusCode().value());
        assertEquals(201, authController.register(new RegisterRequest("A", "a@b.com", "pw")).getStatusCode().value());
        verify(authService, times(1)).login(any());
        verify(authService, times(1)).register(any());
    }

    @Test
    void loginPropagatesServiceException() {
        when(authService.login(any())).thenThrow(new RuntimeException("Auth failed"));
        assertThatThrownBy(() -> authController.login(new LoginRequest("a@b.com", "bad")))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Auth failed");
    }
}
