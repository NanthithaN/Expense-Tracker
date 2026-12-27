package com.expensetracker.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ForbiddenAccessExceptionTest {

    @Test
    void constructorSetsMessageTest() {
        ForbiddenAccessException exception =
                new ForbiddenAccessException("Access forbidden");

        assertEquals("Access forbidden", exception.getMessage());
    }

    @Test
    void exceptionIsRuntimeExceptionTest() {
        ForbiddenAccessException exception =
                new ForbiddenAccessException("Forbidden");

        assertTrue(exception instanceof RuntimeException);
    }

    @Test
    void constructorAcceptsNullMessageTest() {
        ForbiddenAccessException exception =
                new ForbiddenAccessException(null);

        assertNull(exception.getMessage());
    }
}