package com.expensetracker.service;

import com.expensetracker.controller.AdminIncomeController;
import com.expensetracker.dto.DashboardDtos.CategoryBreakdownItem;
import com.expensetracker.dto.DashboardDtos.DashboardSummaryResponse;
import com.expensetracker.dto.DashboardDtos.TopExpenseItem;
import com.expensetracker.entity.Expense;
import com.expensetracker.entity.FinancialSetting;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.FinancialSettingRepository;
import com.expensetracker.repository.projection.CategorySpendProjection;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Single source of truth for dashboard and summary calculations so totals
 * always match exactly to the paisa using BigDecimal and DB-side aggregation.
 */
@Service
public class SummaryCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final ExpenseRepository expenseRepository;
    private final FinancialSettingRepository settingRepository;

    public SummaryCalculator(ExpenseRepository expenseRepository, FinancialSettingRepository settingRepository) {
        this.expenseRepository = expenseRepository;
        this.settingRepository = settingRepository;
    }

    @Transactional(readOnly = true)
    public SummaryData calculate(Long ownerId, LocalDate fromDate, LocalDate toDate) {
        return compute(ownerId, fromDate, toDate);
    }

    private SummaryData compute(Long ownerId, LocalDate fromDate, LocalDate toDate) {
        BigDecimal rawTotal = expenseRepository.sumAmountByOwnerAndPeriod(ownerId, fromDate, toDate);
        BigDecimal totalSpending = (rawTotal == null ? BigDecimal.ZERO : rawTotal).setScale(2, RoundingMode.HALF_UP);
        long totalExpenses = expenseRepository.countByOwnerAndPeriod(ownerId, fromDate, toDate);

        List<CategorySpendProjection> rows = expenseRepository.aggregateByCategory(ownerId, fromDate, toDate);
        List<CategoryBreakdownItem> breakdown = rows.stream()
                .map(row -> {
                    BigDecimal catTotal = (row.getTotalAmount() == null ? BigDecimal.ZERO : row.getTotalAmount())
                            .setScale(2, RoundingMode.HALF_UP);
                    BigDecimal pct = calculatePercentage(catTotal, totalSpending);
                    return new CategoryBreakdownItem(
                            row.getCategoryId(),
                            row.getCategoryName(),
                            row.getCategoryColor(),
                            catTotal,
                            pct,
                            row.getExpenseCount() == null ? 0L : row.getExpenseCount()
                    );
                })
                .toList();

        List<Expense> topEntities = expenseRepository.findTopExpenses(ownerId, fromDate, toDate, PageRequest.of(0, 500));
        List<TopExpenseItem> topExpenses = mapTopExpenses(topEntities);

        return new SummaryData(ownerId, fromDate, toDate, totalSpending, totalExpenses, breakdown, topExpenses);
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse toDashboardResponse(Long ownerId, LocalDate fromDate, LocalDate toDate) {
        SummaryData data = compute(ownerId, fromDate, toDate);
        return new DashboardSummaryResponse(
                data.periodFrom(),
                data.periodTo(),
                data.totalSpending(),
                data.totalExpenses(),
                null,
                null,
                null,
                null,
                null,
                data.categoryBreakdown(),
                data.topExpenses()
        );
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse toCategoryDashboardResponse(
            Long categoryId,
            String categoryName,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        BigDecimal rawTotal = expenseRepository.sumAmountByCategoryAndPeriod(categoryId, fromDate, toDate);
        BigDecimal totalSpending = (rawTotal == null ? BigDecimal.ZERO : rawTotal).setScale(2, RoundingMode.HALF_UP);
        long totalExpenses = expenseRepository.countByCategoryAndPeriod(categoryId, fromDate, toDate);

        List<CategorySpendProjection> rows = expenseRepository.aggregateBySingleCategory(categoryId, fromDate, toDate);
        List<CategoryBreakdownItem> breakdown = mapBreakdown(rows, totalSpending);
        List<Expense> topEntities = expenseRepository.findTopExpensesByCategory(categoryId, fromDate, toDate, PageRequest.of(0, 5));
        List<TopExpenseItem> topExpenses = mapTopExpenses(topEntities);

        return new DashboardSummaryResponse(
                fromDate,
                toDate,
                totalSpending,
                totalExpenses,
                null,
                null,
                null,
                null,
                categoryName,
                breakdown,
                topExpenses
        );
    }

    @Transactional(readOnly = true)
    public SummaryData calculateGlobal(LocalDate fromDate, LocalDate toDate) {
        return computeGlobal(fromDate, toDate);
    }

    private SummaryData computeGlobal(LocalDate fromDate, LocalDate toDate) {
        BigDecimal rawTotal = expenseRepository.sumAmountByPeriod(fromDate, toDate);
        BigDecimal totalSpending = (rawTotal == null ? BigDecimal.ZERO : rawTotal).setScale(2, RoundingMode.HALF_UP);
        long totalExpenses = expenseRepository.countByPeriod(fromDate, toDate);

        List<CategorySpendProjection> rows = expenseRepository.aggregateByCategoryGlobal(fromDate, toDate);
        List<CategoryBreakdownItem> breakdown = mapBreakdown(rows, totalSpending);
        List<Expense> topEntities = expenseRepository.findTopExpensesGlobal(fromDate, toDate, PageRequest.of(0, 500));
        List<TopExpenseItem> topExpenses = mapTopExpenses(topEntities);

        return new SummaryData(null, fromDate, toDate, totalSpending, totalExpenses, breakdown, topExpenses);
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse toGlobalDashboardResponse(LocalDate fromDate, LocalDate toDate) {
        SummaryData data = computeGlobal(fromDate, toDate);
        BigDecimal totalIncome = settingRepository.findById(AdminIncomeController.TOTAL_INCOME_KEY)
                .map(FinancialSetting::getAmount)
                .orElse(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal netSavings = totalIncome.subtract(data.totalSpending()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal savingsRate = calculatePercentage(netSavings, totalIncome);
        String expenseStatus = "LOW";
        if (totalIncome.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal threshold = totalIncome.multiply(new BigDecimal("0.70"));
            expenseStatus = data.totalSpending().compareTo(threshold) > 0 ? "HIGH" : "LOW";
        } else if (data.totalSpending().compareTo(BigDecimal.ZERO) > 0) {
            expenseStatus = "HIGH";
        }

        return new DashboardSummaryResponse(
                data.periodFrom(),
                data.periodTo(),
                data.totalSpending(),
                data.totalExpenses(),
                totalIncome,
                netSavings,
                savingsRate,
                expenseStatus,
                null,
                data.categoryBreakdown(),
                data.topExpenses()
        );
    }

    private List<CategoryBreakdownItem> mapBreakdown(List<CategorySpendProjection> rows, BigDecimal totalSpending) {
        return rows.stream()
                .map(row -> {
                    BigDecimal catTotal = (row.getTotalAmount() == null ? BigDecimal.ZERO : row.getTotalAmount())
                            .setScale(2, RoundingMode.HALF_UP);
                    BigDecimal pct = calculatePercentage(catTotal, totalSpending);
                    return new CategoryBreakdownItem(
                            row.getCategoryId(),
                            row.getCategoryName(),
                            row.getCategoryColor(),
                            catTotal,
                            pct,
                            row.getExpenseCount() == null ? 0L : row.getExpenseCount()
                    );
                })
                .toList();
    }

    private List<TopExpenseItem> mapTopExpenses(List<Expense> topEntities) {
        return topEntities.stream()
                .map(e -> {
                    String mainName = "Uncategorized";
                    String subName = "-";
                    String displayName = "Uncategorized";
                    if (e.getCategory() != null) {
                        displayName = e.getCategory().getName();
                        if (e.getCategory().getParent() != null) {
                            mainName = e.getCategory().getParent().getName();
                            subName = e.getCategory().getName();
                        } else {
                            mainName = e.getCategory().getName();
                        }
                    }
                    return new TopExpenseItem(
                            e.getId(),
                            e.getDescription(),
                            e.getAmount().setScale(2, RoundingMode.HALF_UP),
                            e.getSpentOn(),
                            displayName,
                            mainName,
                            subName
                    );
                })
                .toList();
    }

    public BigDecimal calculatePercentage(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) == 0) {
            return ZERO_MONEY;
        }
        return part.multiply(HUNDRED).divide(total, 2, RoundingMode.HALF_UP);
    }
}
