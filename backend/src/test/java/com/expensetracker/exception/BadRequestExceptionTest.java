package com.expensetracker.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BadRequestExceptionTest {

    @Test
    void constructorSetsMessageTest() {
        BadRequestException exception =
                new BadRequestException("Invalid request");

        assertEquals("Invalid request", exception.getMessage());
    }

    @Test
    void exceptionIsRuntimeExceptionTest() {
        BadRequestException exception =
                new BadRequestException("Bad request");

        assertTrue(exception instanceof RuntimeException);
    }

    @Test
    void constructorAcceptsNullMessageTest() {
        BadRequestException exception =
                new BadRequestException(null);

        assertNull(exception.getMessage());
    }
}