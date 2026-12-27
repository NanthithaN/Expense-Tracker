package com.expensetracker.exception;

import com.expensetracker.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();

        request = new MockHttpServletRequest();
        request.setRequestURI("/api/expenses");
        request.setMethod("GET");
    }

    // 1. Validation handler

    @Test
    void handleValidationTest() {

        Object target = new Object();

        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(target, "expense");

        bindingResult.addError(
                new FieldError(
                        "expense",
                        "amount",
                        "Amount is required"
                )
        );

        MethodArgumentNotValidException exception =
                new MethodArgumentNotValidException(
                        null,
                        bindingResult
                );

        var response = handler.handleValidation(exception, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void handleValidationWithDuplicateFieldErrorsTest() {

        Object target = new Object();

        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(target, "expense");

        bindingResult.addError(
                new FieldError(
                        "expense",
                        "amount",
                        "Amount is required"
                )
        );

        bindingResult.addError(
                new FieldError(
                        "expense",
                        "amount",
                        "Amount must be positive"
                )
        );

        MethodArgumentNotValidException exception =
                new MethodArgumentNotValidException(
                        null,
                        bindingResult
                );

        var response = handler.handleValidation(exception, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void handleValidationWithoutFieldErrorsTest() {

        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(
                        new Object(),
                        "expense"
                );

        MethodArgumentNotValidException exception =
                new MethodArgumentNotValidException(
                        null,
                        bindingResult
                );

        var response = handler.handleValidation(exception, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    // 2. Bad request handler

    @Test
    void handleBadRequestWithCustomExceptionTest() {

        BadRequestException exception =
                new BadRequestException("Invalid amount");

        var response = handler.handleBadRequest(exception, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void handleBadRequestWithUnreadableMessageTest() {

        HttpMessageNotReadableException exception =
                new HttpMessageNotReadableException(
                        "Invalid JSON",
                        new MockHttpInputMessage(new byte[0])
                );

        var response = handler.handleBadRequest(exception, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void handleBadRequestWithTypeMismatchTest() {

        MethodArgumentTypeMismatchException exception =
                new MethodArgumentTypeMismatchException(
                        "abc",
                        Long.class,
                        "id",
                        null,
                        null
                );

        var response = handler.handleBadRequest(exception, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    // 3. Authentication handler

    @Test
    void handleAuthWithBadCredentialsTest() {

        BadCredentialsException exception =
                new BadCredentialsException("Invalid credentials");

        var response = handler.handleAuth(exception, request);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    // 4. Forbidden handler

    @Test
    void handleForbiddenWithCustomExceptionTest() {

        ForbiddenAccessException exception =
                new ForbiddenAccessException("Admin access required");

        var response = handler.handleForbidden(exception, request);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void handleForbiddenWithAccessDeniedTest() {

        AccessDeniedException exception =
                new AccessDeniedException("Access denied");

        var response = handler.handleForbidden(exception, request);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    // 5. Resource not found handler

    @Test
    void handleNotFoundTest() {

        ResourceNotFoundException exception =
                new ResourceNotFoundException("Expense not found");

        var response = handler.handleNotFound(exception, request);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    // 6. Conflict handler

    @Test
    void handleConflictWithCustomExceptionTest() {

        ConflictException exception =
                new ConflictException("Email already exists");

        var response = handler.handleConflict(exception, request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void handleConflictWithDataIntegrityViolationTest() {

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Database constraint violation"
                );

        var response = handler.handleConflict(exception, request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    // 7. Unexpected exception handler

    @Test
    void handleUnexpectedTest() {

        Exception exception =
                new Exception("Unexpected error");

        var response = handler.handleUnexpected(exception, request);

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());
    }
}