package com.expensetracker.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class SchedulingConfigTest {
    @Test
    void canInstantiate() {
        assertNotNull(new SchedulingConfig());
    }
}
