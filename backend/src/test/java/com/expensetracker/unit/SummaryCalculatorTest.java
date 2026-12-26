package com.expensetracker.unit;

import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.service.SummaryCalculator;
import com.expensetracker.service.SummaryData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SummaryCalculatorTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @InjectMocks
    private SummaryCalculator summaryCalculator;

    @Test
    void handlesDivisionByZeroGracefully() {
        assertEquals(new BigDecimal("0.00"), summaryCalculator.calculatePercentage(new BigDecimal("50.00"), BigDecimal.ZERO));
        assertEquals(new BigDecimal("0.00"), summaryCalculator.calculatePercentage(new BigDecimal("50.00"), null));
    }

    @Test
    void calculatesExactPercentage() {
        assertEquals(new BigDecimal("33.33"), summaryCalculator.calculatePercentage(new BigDecimal("100.00"), new BigDecimal("300.00")));
    }

    @Test
    void returnsZeroTotalsWhenNoExpensesInPeriod() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        when(expenseRepository.sumAmountByOwnerAndPeriod(1L, from, to)).thenReturn(BigDecimal.ZERO);
        when(expenseRepository.countByOwnerAndPeriod(1L, from, to)).thenReturn(0L);
        when(expenseRepository.aggregateByCategory(1L, from, to)).thenReturn(List.of());
        when(expenseRepository.findTopExpenses(eq(1L), eq(from), eq(to), any())).thenReturn(List.of());

        SummaryData data = summaryCalculator.calculate(1L, from, to);
        assertEquals(new BigDecimal("0.00"), data.totalSpending());
        assertEquals(0L, data.totalExpenses());
        assertEquals(0, data.categoryBreakdown().size());
        assertEquals(0, data.topExpenses().size());
    }
}
