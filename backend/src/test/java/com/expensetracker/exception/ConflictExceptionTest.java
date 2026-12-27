package com.expensetracker.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConflictExceptionTest {

    @Test
    void constructorSetsMessageTest() {
        ConflictException exception =
                new ConflictException("Duplicate resource");

        assertEquals("Duplicate resource", exception.getMessage());
    }

    @Test
    void exceptionIsRuntimeExceptionTest() {
        ConflictException exception =
                new ConflictException("Conflict");

        assertTrue(exception instanceof RuntimeException);
    }

    @Test
    void constructorAcceptsNullMessageTest() {
        ConflictException exception =
                new ConflictException(null);

        assertNull(exception.getMessage());
    }
}