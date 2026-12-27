package com.expensetracker.service;

import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.FinancialSettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SummaryCalculatorTest {

    @Mock private ExpenseRepository expenseRepository;
    @Mock private FinancialSettingRepository settingRepository;
    @InjectMocks private SummaryCalculator calculator;

    @Test
    void percentageAndZeroTotals() {
        assertEquals(new BigDecimal("0.00"), calculator.calculatePercentage(new BigDecimal("50.00"), BigDecimal.ZERO));
        assertEquals(new BigDecimal("0.00"), calculator.calculatePercentage(new BigDecimal("50.00"), null));
        assertEquals(new BigDecimal("33.33"), calculator.calculatePercentage(new BigDecimal("100.00"), new BigDecimal("300.00")));

        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        when(expenseRepository.sumAmountByOwnerAndPeriod(1L, from, to)).thenReturn(BigDecimal.ZERO);
        when(expenseRepository.countByOwnerAndPeriod(1L, from, to)).thenReturn(0L);
        when(expenseRepository.aggregateByCategory(1L, from, to)).thenReturn(List.of());
        when(expenseRepository.findTopExpenses(eq(1L), eq(from), eq(to), any())).thenReturn(List.of());
        assertEquals(new BigDecimal("0.00"), calculator.toDashboardResponse(1L, from, to).totalSpending());

        when(expenseRepository.sumAmountByPeriod(from, to)).thenReturn(BigDecimal.ZERO);
        when(expenseRepository.countByPeriod(from, to)).thenReturn(0L);
        when(expenseRepository.aggregateByCategoryGlobal(from, to)).thenReturn(List.of());
        when(expenseRepository.findTopExpensesGlobal(eq(from), eq(to), any())).thenReturn(List.of());
        when(settingRepository.findById("TOTAL_INCOME")).thenReturn(Optional.empty());
        assertEquals("LOW", calculator.toGlobalDashboardResponse(from, to).expenseStatus());
    }
}
