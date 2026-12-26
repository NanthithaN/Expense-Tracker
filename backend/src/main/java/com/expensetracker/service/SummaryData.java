package com.expensetracker.service;

import com.expensetracker.dto.DashboardDtos.CategoryBreakdownItem;
import com.expensetracker.dto.DashboardDtos.TopExpenseItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SummaryData(
        Long ownerId,
        LocalDate periodFrom,
        LocalDate periodTo,
        BigDecimal totalSpending,
        long totalExpenses,
        List<CategoryBreakdownItem> categoryBreakdown,
        List<TopExpenseItem> topExpenses
) {}
