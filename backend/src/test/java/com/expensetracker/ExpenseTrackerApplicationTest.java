package com.expensetracker;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mockStatic;

class ExpenseTrackerApplicationTest {

    @Test
    void constructorAndMainInvokeSpringApplicationRun() {
        assertNotNull(new ExpenseTrackerApplication());
        try (MockedStatic<SpringApplication> mocked = mockStatic(SpringApplication.class)) {
            mocked.when(() -> SpringApplication.run(ExpenseTrackerApplication.class, new String[0]))
                    .thenReturn(null);
            ExpenseTrackerApplication.main(new String[0]);
            mocked.verify(() -> SpringApplication.run(ExpenseTrackerApplication.class, new String[0]));
        }
    }
}
