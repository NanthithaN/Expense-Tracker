package com.expensetracker.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResourceNotFoundExceptionTest {

    @Test
    void constructorSetsMessageTest() {
        ResourceNotFoundException exception =
                new ResourceNotFoundException("Expense not found");

        assertEquals("Expense not found", exception.getMessage());
    }

    @Test
    void exceptionIsRuntimeExceptionTest() {
        ResourceNotFoundException exception =
                new ResourceNotFoundException("Not found");

        assertTrue(exception instanceof RuntimeException);
    }

    @Test
    void constructorAcceptsNullMessageTest() {
        ResourceNotFoundException exception =
                new ResourceNotFoundException(null);

        assertNull(exception.getMessage());
    }
}