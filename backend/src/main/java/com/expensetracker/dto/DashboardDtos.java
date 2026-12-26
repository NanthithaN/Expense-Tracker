package com.expensetracker.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class DashboardDtos {
    private DashboardDtos() {}

    public record CategoryBreakdownItem(
            Long categoryId,
            String categoryName,
            String categoryColor,
            BigDecimal totalAmount,
            BigDecimal percentageShare,
            long expenseCount
    ) {}

    public record TopExpenseItem(
            Long id,
            String description,
            BigDecimal amount,
            LocalDate spentOn,
            String categoryName,
            String mainCategoryName,
            String subCategoryName
    ) {}

    public record DashboardSummaryResponse(
            LocalDate periodFrom,
            LocalDate periodTo,
            BigDecimal totalSpending,
            long totalExpenses,
            BigDecimal totalIncome,
            BigDecimal netSavings,
            BigDecimal savingsRate,
            String expenseStatus,
            String assignedCategoryName,
            List<CategoryBreakdownItem> categoryBreakdown,
            List<TopExpenseItem> topExpenses
    ) {}
}
