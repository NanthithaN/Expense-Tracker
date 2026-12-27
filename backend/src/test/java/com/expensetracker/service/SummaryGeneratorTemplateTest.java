
package com.expensetracker.service;

import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SummaryGeneratorTemplateTest {

    private SummaryCalculator summaryCalculator;
    private SummaryJob job;
    private User owner;
    private TestSummaryGenerator generator;

    private LocalDate fromDate;
    private LocalDate toDate;

    @BeforeEach
    void setUp() {
        summaryCalculator = mock(SummaryCalculator.class);
        job = mock(SummaryJob.class);
        owner = mock(User.class);

        fromDate = LocalDate.of(2026, 1, 1);
        toDate = LocalDate.of(2026, 1, 31);

        generator = new TestSummaryGenerator(summaryCalculator);
    }

    @Test
    void supportsReturnsDeliveryMethodTest() {
        assertEquals(DeliveryMethod.CSV, generator.supports());
    }

    @Test
    void generateAndDeliverUsesGlobalCalculationForAdminTest() {
        when(job.getOwner()).thenReturn(owner);
        when(job.getPeriodFrom()).thenReturn(fromDate);
        when(job.getPeriodTo()).thenReturn(toDate);
        when(owner.getRole()).thenReturn(Role.ADMIN);

        generator.generateAndDeliver(job);

        verify(summaryCalculator).calculateGlobal(fromDate, toDate);
        verify(summaryCalculator, never())
                .calculate(anyLong(), any(), any());
    }

    @Test
    void generateAndDeliverUsesOwnerCalculationForRegularUserTest() {
        when(job.getOwner()).thenReturn(owner);
        when(job.getPeriodFrom()).thenReturn(fromDate);
        when(job.getPeriodTo()).thenReturn(toDate);
        when(owner.getRole()).thenReturn(Role.USER);
        when(owner.getId()).thenReturn(10L);

        generator.generateAndDeliver(job);

        verify(summaryCalculator).calculate(10L, fromDate, toDate);
        verify(summaryCalculator, never())
                .calculateGlobal(any(), any());
    }

    @Test
    void generateAndDeliverReturnsNullWhenDeliverReturnsNullTest() {
        when(job.getOwner()).thenReturn(owner);
        when(job.getPeriodFrom()).thenReturn(fromDate);
        when(job.getPeriodTo()).thenReturn(toDate);
        when(owner.getRole()).thenReturn(Role.USER);
        when(owner.getId()).thenReturn(10L);

        String result = generator.generateAndDeliver(job);

        assertNull(result);
    }

    @Test
    void generateAndDeliverPropagatesDeliveryExceptionTest() {
        when(job.getOwner()).thenReturn(owner);
        when(job.getPeriodFrom()).thenReturn(fromDate);
        when(job.getPeriodTo()).thenReturn(toDate);
        when(owner.getRole()).thenReturn(Role.USER);
        when(owner.getId()).thenReturn(10L);

        generator.setDeliveryException(true);

        assertThrows(
                RuntimeException.class,
                () -> generator.generateAndDeliver(job)
        );
    }

    @Test
    void generateAndDeliverPropagatesCalculationExceptionTest() {
        when(job.getOwner()).thenReturn(owner);
        when(job.getPeriodFrom()).thenReturn(fromDate);
        when(job.getPeriodTo()).thenReturn(toDate);
        when(owner.getRole()).thenReturn(Role.USER);
        when(owner.getId()).thenReturn(10L);

        when(summaryCalculator.calculate(10L, fromDate, toDate))
                .thenThrow(new RuntimeException("Calculation failed"));

        assertThrows(
                RuntimeException.class,
                () -> generator.generateAndDeliver(job)
        );

        verify(summaryCalculator).calculate(10L, fromDate, toDate);
    }

    private static class TestSummaryGenerator
            extends SummaryGeneratorTemplate {

        private boolean deliveryException;

        TestSummaryGenerator(SummaryCalculator summaryCalculator) {
            super(summaryCalculator);
        }

        @Override
        public DeliveryMethod supports() {
            return DeliveryMethod.CSV;
        }

        @Override
        protected String deliver(SummaryJob job, SummaryData data) {
            if (deliveryException) {
                throw new RuntimeException("Delivery failed");
            }

            return null;
        }

        void setDeliveryException(boolean deliveryException) {
            this.deliveryException = deliveryException;
        }
    }
}
