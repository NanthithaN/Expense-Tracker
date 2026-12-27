
package com.expensetracker.service;

import com.expensetracker.controller.AdminIncomeController;
import com.expensetracker.dto.DashboardDtos.CategoryBreakdownItem;
import com.expensetracker.dto.DashboardDtos.DashboardSummaryResponse;
import com.expensetracker.dto.DashboardDtos.TopExpenseItem;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Expense;
import com.expensetracker.entity.FinancialSetting;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.FinancialSettingRepository;
import com.expensetracker.repository.projection.CategorySpendProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SummaryCalculatorTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private FinancialSettingRepository settingRepository;

    @InjectMocks
    private SummaryCalculator summaryCalculator;

    private final Long ownerId = 1L;
    private final LocalDate fromDate = LocalDate.of(2026, 1, 1);
    private final LocalDate toDate = LocalDate.of(2026, 1, 31);

    private CategorySpendProjection projection(
            Long id, String name, String color,
            BigDecimal amount, Long count) {

        CategorySpendProjection row = mock(CategorySpendProjection.class);
        when(row.getCategoryId()).thenReturn(id);
        when(row.getCategoryName()).thenReturn(name);
        when(row.getCategoryColor()).thenReturn(color);
        when(row.getTotalAmount()).thenReturn(amount);
        when(row.getExpenseCount()).thenReturn(count);
        return row;
    }

    private Expense expense(
            Long id, String description, BigDecimal amount,
            LocalDate date, Category category) {

        Expense e = mock(Expense.class);
        when(e.getId()).thenReturn(id);
        when(e.getDescription()).thenReturn(description);
        when(e.getAmount()).thenReturn(amount);
        when(e.getSpentOn()).thenReturn(date);
        when(e.getCategory()).thenReturn(category);
        return e;
    }

    private Category category(String name, Category parent) {
        Category c = mock(Category.class);
        when(c.getName()).thenReturn(name);
        when(c.getParent()).thenReturn(parent);
        return c;
    }

    private void stubCalculateDefaults() {
        when(expenseRepository.sumAmountByOwnerAndPeriod(
                ownerId, fromDate, toDate))
                .thenReturn(new BigDecimal("100.00"));

        when(expenseRepository.countByOwnerAndPeriod(
                ownerId, fromDate, toDate))
                .thenReturn(2L);

        when(expenseRepository.aggregateByCategory(
                ownerId, fromDate, toDate))
                .thenReturn(List.of());

        when(expenseRepository.findTopExpenses(
                eq(ownerId), eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of());
    }

    @Test
    void calculateReturnsCorrectSummaryTest() {
        CategorySpendProjection row = projection(
                5L, "Food", "#FF0000",
                new BigDecimal("60.00"), 2L);

        Expense top = expense(
                10L, "Lunch", new BigDecimal("60.00"),
                fromDate, category("Food", null));

        when(expenseRepository.sumAmountByOwnerAndPeriod(
                ownerId, fromDate, toDate))
                .thenReturn(new BigDecimal("100"));

        when(expenseRepository.countByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(2L);

        when(expenseRepository.aggregateByCategory(
                ownerId, fromDate, toDate)).thenReturn(List.of(row));

        when(expenseRepository.findTopExpenses(
                eq(ownerId), eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of(top));

        SummaryData result = summaryCalculator.calculate(
                ownerId, fromDate, toDate);

        assertEquals(ownerId, result.ownerId());
        assertEquals(new BigDecimal("100.00"), result.totalSpending());
        assertEquals(2L, result.totalExpenses());
        assertEquals(1, result.categoryBreakdown().size());
        assertEquals(new BigDecimal("60.00"),
                result.categoryBreakdown().get(0).totalAmount());
        assertEquals(new BigDecimal("60.00"),
                result.categoryBreakdown().get(0).percentageShare());
        assertEquals(1, result.topExpenses().size());
        assertEquals("Food", result.topExpenses().get(0).mainCategoryName());
    }

    @Test
    void calculateHandlesNullTotalTest() {
        when(expenseRepository.sumAmountByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(null);

        when(expenseRepository.countByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(0L);

        when(expenseRepository.aggregateByCategory(
                ownerId, fromDate, toDate)).thenReturn(List.of());

        when(expenseRepository.findTopExpenses(
                eq(ownerId), eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of());

        SummaryData result = summaryCalculator.calculate(
                ownerId, fromDate, toDate);

        assertEquals(new BigDecimal("0.00"), result.totalSpending());
        assertEquals(0L, result.totalExpenses());
    }

    @Test
    void calculateHandlesNullCategoryValuesTest() {
        CategorySpendProjection row = projection(
                5L, "Food", "#FF0000", null, null);

        when(expenseRepository.sumAmountByOwnerAndPeriod(
                ownerId, fromDate, toDate))
                .thenReturn(new BigDecimal("100"));

        when(expenseRepository.countByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(1L);

        when(expenseRepository.aggregateByCategory(
                ownerId, fromDate, toDate)).thenReturn(List.of(row));

        when(expenseRepository.findTopExpenses(
                eq(ownerId), eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of());

        SummaryData result = summaryCalculator.calculate(
                ownerId, fromDate, toDate);

        CategoryBreakdownItem item = result.categoryBreakdown().get(0);

        assertEquals(new BigDecimal("0.00"), item.totalAmount());
        assertEquals(new BigDecimal("0.00"), item.percentageShare());
        assertEquals(0L, item.expenseCount());
    }

    @Test
    void toDashboardResponseMapsSummaryTest() {
        stubCalculateDefaults();

        DashboardSummaryResponse result =
                summaryCalculator.toDashboardResponse(
                        ownerId, fromDate, toDate);

        assertEquals(fromDate, result.periodFrom());
        assertEquals(toDate, result.periodTo());
        assertEquals(new BigDecimal("100.00"), result.totalSpending());
        assertEquals(2L, result.totalExpenses());

        verify(expenseRepository).sumAmountByOwnerAndPeriod(
                ownerId, fromDate, toDate);
    }

    @Test
    void toCategoryDashboardResponseReturnsCorrectDataTest() {
        CategorySpendProjection row = projection(
                5L, "Food", "#FF0000",
                new BigDecimal("50"), 2L);

        Expense top = expense(
                10L, "Dinner", new BigDecimal("50"),
                fromDate, category("Food", null));

        when(expenseRepository.sumAmountByCategoryAndPeriod(
                5L, fromDate, toDate)).thenReturn(new BigDecimal("50"));

        when(expenseRepository.countByCategoryAndPeriod(
                5L, fromDate, toDate)).thenReturn(2L);

        when(expenseRepository.aggregateBySingleCategory(
                5L, fromDate, toDate)).thenReturn(List.of(row));

        when(expenseRepository.findTopExpensesByCategory(
                eq(5L), eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of(top));

        DashboardSummaryResponse result =
                summaryCalculator.toCategoryDashboardResponse(
                        5L, "Food", fromDate, toDate);

        assertEquals(new BigDecimal("50.00"), result.totalSpending());
        assertEquals(2L, result.totalExpenses());
        assertEquals(1, result.categoryBreakdown().size());
        assertEquals(1, result.topExpenses().size());

        verify(expenseRepository).findTopExpensesByCategory(
                eq(5L), eq(fromDate), eq(toDate),
                eq(PageRequest.of(0, 5)));
    }

    @Test
    void toCategoryDashboardResponseHandlesNullTotalTest() {
        when(expenseRepository.sumAmountByCategoryAndPeriod(
                5L, fromDate, toDate)).thenReturn(null);

        when(expenseRepository.countByCategoryAndPeriod(
                5L, fromDate, toDate)).thenReturn(0L);

        when(expenseRepository.aggregateBySingleCategory(
                5L, fromDate, toDate)).thenReturn(List.of());

        when(expenseRepository.findTopExpensesByCategory(
                eq(5L), eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of());

        DashboardSummaryResponse result =
                summaryCalculator.toCategoryDashboardResponse(
                        5L, "Food", fromDate, toDate);

        assertEquals(new BigDecimal("0.00"), result.totalSpending());
        assertEquals(0L, result.totalExpenses());
    }

    @Test
    void calculateGlobalReturnsCorrectSummaryTest() {
        CategorySpendProjection row = projection(
                5L, "Food", "#FF0000",
                new BigDecimal("40"), 2L);

        Expense top = expense(
                10L, "Lunch", new BigDecimal("40"),
                fromDate, category("Food", null));

        when(expenseRepository.sumAmountByPeriod(fromDate, toDate))
                .thenReturn(new BigDecimal("100"));

        when(expenseRepository.countByPeriod(fromDate, toDate))
                .thenReturn(3L);

        when(expenseRepository.aggregateByCategoryGlobal(fromDate, toDate))
                .thenReturn(List.of(row));

        when(expenseRepository.findTopExpensesGlobal(
                eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of(top));

        SummaryData result =
                summaryCalculator.calculateGlobal(fromDate, toDate);

        assertNull(result.ownerId());
        assertEquals(new BigDecimal("100.00"), result.totalSpending());
        assertEquals(3L, result.totalExpenses());
        assertEquals(1, result.categoryBreakdown().size());
        assertEquals(1, result.topExpenses().size());

        verify(expenseRepository).findTopExpensesGlobal(
                eq(fromDate), eq(toDate), eq(PageRequest.of(0, 500)));
    }

    @Test
    void calculateGlobalHandlesNullTotalTest() {
        when(expenseRepository.sumAmountByPeriod(fromDate, toDate))
                .thenReturn(null);

        when(expenseRepository.countByPeriod(fromDate, toDate))
                .thenReturn(0L);

        when(expenseRepository.aggregateByCategoryGlobal(fromDate, toDate))
                .thenReturn(List.of());

        when(expenseRepository.findTopExpensesGlobal(
                eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of());

        SummaryData result =
                summaryCalculator.calculateGlobal(fromDate, toDate);

        assertEquals(new BigDecimal("0.00"), result.totalSpending());
        assertEquals(0L, result.totalExpenses());
    }

    @Test
    void toGlobalDashboardResponseWithIncomeAndLowExpensesTest() {
        stubGlobalSummary(new BigDecimal("50"), 2L);

        FinancialSetting setting = mock(FinancialSetting.class);
        when(setting.getAmount()).thenReturn(new BigDecimal("100"));

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY))
                .thenReturn(Optional.of(setting));

        DashboardSummaryResponse result =
                summaryCalculator.toGlobalDashboardResponse(
                        fromDate, toDate);

        assertEquals(new BigDecimal("100.00"), result.totalIncome());
        assertEquals(new BigDecimal("50.00"), result.netSavings());
        assertEquals(new BigDecimal("50.00"), result.savingsRate());
        assertEquals("LOW", result.expenseStatus());
    }

    @Test
    void toGlobalDashboardResponseWithHighExpensesTest() {
        stubGlobalSummary(new BigDecimal("80"), 2L);

        FinancialSetting setting = mock(FinancialSetting.class);
        when(setting.getAmount()).thenReturn(new BigDecimal("100"));

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY))
                .thenReturn(Optional.of(setting));

        DashboardSummaryResponse result =
                summaryCalculator.toGlobalDashboardResponse(
                        fromDate, toDate);

        assertEquals(new BigDecimal("100.00"), result.totalIncome());
        assertEquals(new BigDecimal("20.00"), result.netSavings());
        assertEquals(new BigDecimal("20.00"), result.savingsRate());
        assertEquals("HIGH", result.expenseStatus());
    }

    @Test
    void toGlobalDashboardResponseWithExactlySeventyPercentExpensesTest() {
        stubGlobalSummary(new BigDecimal("70"), 2L);

        FinancialSetting setting = mock(FinancialSetting.class);
        when(setting.getAmount()).thenReturn(new BigDecimal("100"));

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY))
                .thenReturn(Optional.of(setting));

        DashboardSummaryResponse result =
                summaryCalculator.toGlobalDashboardResponse(
                        fromDate, toDate);

        assertEquals("LOW", result.expenseStatus());
    }

    @Test
    void toGlobalDashboardResponseWithNoIncomeAndNoExpensesTest() {
        stubGlobalSummary(BigDecimal.ZERO, 0L);

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY))
                .thenReturn(Optional.empty());

        DashboardSummaryResponse result =
                summaryCalculator.toGlobalDashboardResponse(
                        fromDate, toDate);

        assertEquals(new BigDecimal("0.00"), result.totalIncome());
        assertEquals(new BigDecimal("0.00"), result.netSavings());
        assertEquals(new BigDecimal("0.00"), result.savingsRate());
        assertEquals("LOW", result.expenseStatus());
    }

    @Test
    void toGlobalDashboardResponseWithNoIncomeButExpensesTest() {
        stubGlobalSummary(new BigDecimal("10"), 1L);

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY))
                .thenReturn(Optional.empty());

        DashboardSummaryResponse result =
                summaryCalculator.toGlobalDashboardResponse(
                        fromDate, toDate);

        assertEquals(new BigDecimal("0.00"), result.totalIncome());
        assertEquals(new BigDecimal("-10.00"), result.netSavings());
        assertEquals(new BigDecimal("0.00"), result.savingsRate());
        assertEquals("HIGH", result.expenseStatus());
    }

    @Test
void toGlobalDashboardResponseWithNullIncomeAmountTest() {
    stubGlobalSummary(new BigDecimal("10"), 1L);

    FinancialSetting setting = mock(FinancialSetting.class);
    when(setting.getAmount()).thenReturn(null);

    when(settingRepository.findById(
            AdminIncomeController.TOTAL_INCOME_KEY))
            .thenReturn(Optional.of(setting));

    DashboardSummaryResponse result =
            summaryCalculator.toGlobalDashboardResponse(
                    fromDate, toDate);

    assertEquals(new BigDecimal("0.00"), result.totalIncome());
    assertEquals(new BigDecimal("-10.00"), result.netSavings());
    assertEquals("HIGH", result.expenseStatus());
}

    @Test
    void mapTopExpensesWithSubCategoryTest() {
        Category parent = mock(Category.class);
        when(parent.getName()).thenReturn("Food");

        Category child = category("Lunch", parent);

        Expense top = expense(
                1L, "Lunch purchase", new BigDecimal("25"),
                fromDate, child);

        when(expenseRepository.sumAmountByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(BigDecimal.TEN);

        when(expenseRepository.countByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(1L);

        when(expenseRepository.aggregateByCategory(
                ownerId, fromDate, toDate)).thenReturn(List.of());

        when(expenseRepository.findTopExpenses(
                eq(ownerId), eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of(top));

        SummaryData result =
                summaryCalculator.calculate(ownerId, fromDate, toDate);

        TopExpenseItem item = result.topExpenses().get(0);

        assertEquals("Lunch", item.categoryName());
        assertEquals("Food", item.mainCategoryName());
        assertEquals("Lunch", item.subCategoryName());
    }

    @Test
    void mapTopExpensesWithMainCategoryTest() {
        Expense top = expense(
                1L, "Groceries", new BigDecimal("25"),
                fromDate, category("Food", null));

        when(expenseRepository.sumAmountByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(BigDecimal.TEN);

        when(expenseRepository.countByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(1L);

        when(expenseRepository.aggregateByCategory(
                ownerId, fromDate, toDate)).thenReturn(List.of());

        when(expenseRepository.findTopExpenses(
                eq(ownerId), eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of(top));

        SummaryData result =
                summaryCalculator.calculate(ownerId, fromDate, toDate);

        TopExpenseItem item = result.topExpenses().get(0);

        assertEquals("Food", item.categoryName());
        assertEquals("Food", item.mainCategoryName());
        assertEquals("-", item.subCategoryName());
    }

    @Test
    void mapTopExpensesWithNullCategoryTest() {
        Expense top = expense(
                1L, "Other", new BigDecimal("25"),
                fromDate, null);

        when(expenseRepository.sumAmountByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(BigDecimal.TEN);

        when(expenseRepository.countByOwnerAndPeriod(
                ownerId, fromDate, toDate)).thenReturn(1L);

        when(expenseRepository.aggregateByCategory(
                ownerId, fromDate, toDate)).thenReturn(List.of());

        when(expenseRepository.findTopExpenses(
                eq(ownerId), eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of(top));

        SummaryData result =
                summaryCalculator.calculate(ownerId, fromDate, toDate);

        TopExpenseItem item = result.topExpenses().get(0);

        assertEquals("Uncategorized", item.categoryName());
        assertEquals("Uncategorized", item.mainCategoryName());
        assertEquals("-", item.subCategoryName());
    }

    @Test
    void calculatePercentageReturnsZeroWhenTotalIsNullTest() {
        assertEquals(new BigDecimal("0.00"),
                summaryCalculator.calculatePercentage(
                        new BigDecimal("50"), null));
    }

    @Test
    void calculatePercentageReturnsZeroWhenTotalIsZeroTest() {
        assertEquals(new BigDecimal("0.00"),
                summaryCalculator.calculatePercentage(
                        new BigDecimal("50"), BigDecimal.ZERO));
    }

    @Test
    void calculatePercentageRoundsHalfUpTest() {
        assertEquals(new BigDecimal("33.33"),
                summaryCalculator.calculatePercentage(
                        BigDecimal.ONE, new BigDecimal("3")));
    }

    @Test
    void calculatePercentageReturnsCorrectPercentageTest() {
        assertEquals(new BigDecimal("25.00"),
                summaryCalculator.calculatePercentage(
                        new BigDecimal("25"), new BigDecimal("100")));
    }

    @Test
    void killBoundaryAndMapBreakdownMutantsTest() {
        // Boundary: totalSpending == 0.00 with zero income => LOW
        stubGlobalSummary(BigDecimal.ZERO, 0L);
        when(settingRepository.findById(AdminIncomeController.TOTAL_INCOME_KEY)).thenReturn(Optional.empty());
        assertEquals("LOW", summaryCalculator.toGlobalDashboardResponse(fromDate, toDate).expenseStatus());

        // Boundary: totalSpending == 70.00 (exact 70%) => LOW, 70.01 => HIGH
        stubGlobalSummary(new BigDecimal("70.00"), 1L);
        when(settingRepository.findById(AdminIncomeController.TOTAL_INCOME_KEY))
                .thenReturn(Optional.of(new FinancialSetting(AdminIncomeController.TOTAL_INCOME_KEY, new BigDecimal("100.00"))));
        assertEquals("LOW", summaryCalculator.toGlobalDashboardResponse(fromDate, toDate).expenseStatus());

        stubGlobalSummary(new BigDecimal("70.01"), 1L);
        assertEquals("HIGH", summaryCalculator.toGlobalDashboardResponse(fromDate, toDate).expenseStatus());

        // Non-null mapBreakdown item with null amount and null count checks
        CategorySpendProjection nonNullRow = projection(10L, "Food", "#16A34A", new BigDecimal("50.00"), 2L);
        CategorySpendProjection nullAmountRow = projection(11L, "Misc", "#999999", null, null);
        when(expenseRepository.sumAmountByPeriod(fromDate, toDate)).thenReturn(new BigDecimal("50.00"));
        when(expenseRepository.countByPeriod(fromDate, toDate)).thenReturn(2L);
        when(expenseRepository.aggregateByCategoryGlobal(fromDate, toDate)).thenReturn(List.of(nonNullRow, nullAmountRow));
        when(expenseRepository.findTopExpensesGlobal(eq(fromDate), eq(toDate), any(PageRequest.class))).thenReturn(List.of());

        SummaryData global = summaryCalculator.calculateGlobal(fromDate, toDate);
        assertEquals(2, global.categoryBreakdown().size());
        assertEquals(new BigDecimal("50.00"), global.categoryBreakdown().get(0).totalAmount());
        assertEquals(2L, global.categoryBreakdown().get(0).expenseCount());
        assertEquals(new BigDecimal("0.00"), global.categoryBreakdown().get(1).totalAmount());
        assertEquals(0L, global.categoryBreakdown().get(1).expenseCount());
    }

    private void stubGlobalSummary(BigDecimal total, long count) {
        when(expenseRepository.sumAmountByPeriod(fromDate, toDate))
                .thenReturn(total);

        when(expenseRepository.countByPeriod(fromDate, toDate))
                .thenReturn(count);

        when(expenseRepository.aggregateByCategoryGlobal(fromDate, toDate))
                .thenReturn(List.of());

        when(expenseRepository.findTopExpensesGlobal(
                eq(fromDate), eq(toDate), any(PageRequest.class)))
                .thenReturn(List.of());
    }
}
