
package com.expensetracker.service;

import com.expensetracker.dto.DashboardDtos.CategoryBreakdownItem;
import com.expensetracker.dto.DashboardDtos.TopExpenseItem;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;
import com.expensetracker.integration.FileStorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CsvSummaryGeneratorTest {

    @Mock
    private SummaryCalculator summaryCalculator;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private SummaryJob job;

    @Mock
    private User owner;

    private CsvSummaryGenerator generator;

    private final LocalDate fromDate = LocalDate.of(2026, 1, 1);
    private final LocalDate toDate = LocalDate.of(2026, 1, 31);

    @BeforeEach
    void setUp() {
        generator = new CsvSummaryGenerator(
                summaryCalculator,
                fileStorageService
        );
    }

    // 1. Check supported delivery method.
    @Test
    void supportsShouldReturnCsvTest() {
        assertEquals(DeliveryMethod.CSV, generator.supports());
    }

    // 2. Check period and CSV headers.
    @Test
    void shouldGenerateHeadersAndPeriodTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        String csv = deliverAndCapture(data);

        assertTrue(csv.contains("Period,2026-01-01 to 2026-01-31"));
        assertTrue(csv.contains("Date,Main Category,Sub Category,Amount(INR)"));
        assertTrue(csv.contains("Category Summary"));
        assertTrue(csv.contains("Category,Count,Total(INR),Share(%)"));
        assertTrue(csv.contains("Top Five Expenses"));
        assertTrue(csv.contains("Description"));
        assertTrue(csv.contains("Total Expenses Count"));
    }

    // 3. Check expense rows.
    @Test
    void shouldGenerateExpenseRowsTest() {
        List<TopExpenseItem> expenses = List.of(
                createExpense(1L, "Lunch", new BigDecimal("250.00"), "Food", "Restaurants"),
                createExpense(2L, "Travel", new BigDecimal("500.00"), "Transport", "Cab")
        );

        SummaryData data = createSummaryData(List.of(), expenses);

        String csv = deliverAndCapture(data);

        assertTrue(csv.contains("Food,Restaurants,250.00"));
        assertTrue(csv.contains("Transport,Cab,500.00"));
    }

    // 4. Check category breakdown.
    @Test
    void shouldGenerateCategoryBreakdownTest() {
        List<CategoryBreakdownItem> categories = List.of(
                createCategory(1L, "Food", "100.00", "50.00", 2L),
                createCategory(2L, "Travel", "100.00", "50.00", 3L)
        );

        SummaryData data = createSummaryData(categories, List.of());

        String csv = deliverAndCapture(data);

        assertTrue(csv.contains("Food,2,100.00,50.00%"));
        assertTrue(csv.contains("Travel,3,100.00,50.00%"));
    }

    // 5. Check comma escaping.
    @Test
    void shouldEscapeCommasTest() {
        List<TopExpenseItem> expenses = List.of(
                createExpense(
                        1L,
                        "Lunch",
                        new BigDecimal("250.00"),
                        "Food, Drinks",
                        "Restaurants"
                )
        );

        SummaryData data = createSummaryData(List.of(), expenses);

        String csv = deliverAndCapture(data);

        assertTrue(csv.contains("\"Food, Drinks\""));
    }

    // 6. Check double quote escaping.
    @Test
    void shouldEscapeDoubleQuotesTest() {
        List<TopExpenseItem> expenses = List.of(
                createExpense(
                        1L,
                        "He said \"Hello\"",
                        new BigDecimal("100.00"),
                        "Food",
                        "Restaurants"
                )
        );

        SummaryData data = createSummaryData(List.of(), expenses);

        String csv = deliverAndCapture(data);

        assertTrue(csv.contains("\"He said \"\"Hello\"\"\""));
    }

    // 7. Check newline escaping.
    @Test
    void shouldEscapeNewlinesTest() {
        List<TopExpenseItem> expenses = List.of(
                createExpense(
                        1L,
                        "Lunch\nDinner",
                        new BigDecimal("300.00"),
                        "Food\nDrinks",
                        "Restaurants"
                )
        );

        SummaryData data = createSummaryData(List.of(), expenses);

        String csv = deliverAndCapture(data);

        assertTrue(csv.contains("\"Food\nDrinks\""));
        assertTrue(csv.contains("\"Lunch\nDinner\""));
    }

    // 8. Check null values.
    @Test
    void shouldHandleNullValuesTest() {
        TopExpenseItem expense = new TopExpenseItem(
                1L,
                null,
                new BigDecimal("100.00"),
                fromDate,
                null,
                null,
                null
        );

        CategoryBreakdownItem category = new CategoryBreakdownItem(
                1L,
                null,
                null,
                new BigDecimal("100.00"),
                new BigDecimal("100.00"),
                1L
        );

        SummaryData data = createSummaryData(
                List.of(category),
                List.of(expense)
        );

        String csv = deliverAndCapture(data);

        assertTrue(csv.contains("2026-01-01,,,100.00"));
        assertTrue(csv.contains(",1,100.00,100.00%"));
    }

    // 9. Check that only five expenses appear in Top Five section.
    @Test
    void topFiveExpensesLimitTest() {
        List<TopExpenseItem> expenses = new ArrayList<>();

        for (int i = 1; i <= 6; i++) {
            expenses.add(
                    createExpense(
                            (long) i,
                            "Expense" + i,
                            new BigDecimal("100.00"),
                            "Food",
                            "Restaurants"
                    )
            );
        }

        SummaryData data = createSummaryData(List.of(), expenses);

        String csv = deliverAndCapture(data);

        int topFiveStart = csv.indexOf("Top Five Expenses");
        int totalStart = csv.indexOf("Total Expenses Count");

        String topFiveSection = csv.substring(topFiveStart, totalStart);

        for (int i = 1; i <= 5; i++) {
            assertTrue(topFiveSection.contains("Expense" + i));
        }

        assertFalse(topFiveSection.contains("Expense6"));
    }

    // 10. Check that all expenses appear in the invoice section.
    @Test
    void allExpensesIncludedInInvoiceSectionTest() {
        List<TopExpenseItem> expenses = new ArrayList<>();

        for (int i = 1; i <= 6; i++) {
            expenses.add(
                    createExpense(
                            (long) i,
                            "Expense" + i,
                            new BigDecimal("100.00"),
                            "Main" + i,
                            "Sub" + i
                    )
            );
        }

        SummaryData data = createSummaryData(List.of(), expenses);

        String csv = deliverAndCapture(data);

        String invoiceHeader =
                "Date,Main Category,Sub Category,Amount(INR)\n";

        int invoiceStart =
                csv.indexOf(invoiceHeader) + invoiceHeader.length();

        int categoryStart = csv.indexOf("Category Summary");

        String invoiceSection =
                csv.substring(invoiceStart, categoryStart);

        for (int i = 1; i <= 6; i++) {
            assertTrue(invoiceSection.contains("Main" + i));
            assertTrue(invoiceSection.contains("Sub" + i));
        }
    }

    // 11. Check empty lists.
    @Test
    void shouldHandleEmptyListsTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        String csv = deliverAndCapture(data);

        assertTrue(csv.contains("Category Summary"));
        assertTrue(csv.contains("Top Five Expenses"));
        assertTrue(csv.contains("Total Expenses Count,0"));
        assertTrue(csv.contains("TOTAL,,,1000.00"));
    }

    // 12. Check UTF-8 Unicode characters.
    @Test
    void shouldGenerateCsvWithUnicodeTextTest() {
        List<TopExpenseItem> expenses = List.of(
                createExpense(
                        1L,
                        "காலை உணவு",
                        new BigDecimal("150.00"),
                        "உணவு",
                        "Restaurants"
                )
        );

        SummaryData data = createSummaryData(List.of(), expenses);

        String csv = deliverAndCapture(data);

        assertTrue(csv.contains("காலை உணவு"));
        assertTrue(csv.contains("உணவு"));
    }

    // 13. Check file key and stored content.
    @Test
    void shouldStoreFileWithCorrectKeyTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        prepareJob();

        String result = generator.deliver(job, data);

        assertEquals("summary-10-20.csv", result);

        verify(fileStorageService).store(
                eq("summary-10-20.csv"),
                any(byte[].class)
        );
    }

    // Helper: prepare mocked job and owner.
    private void prepareJob() {
        when(job.getOwner()).thenReturn(owner);
        when(owner.getId()).thenReturn(10L);
        when(job.getId()).thenReturn(20L);
    }

    // Helper: generate CSV and capture stored content.
    private String deliverAndCapture(SummaryData data) {
        prepareJob();

        generator.deliver(job, data);

        return captureStoredCsv();
    }

    // Helper: create SummaryData.
    private SummaryData createSummaryData(
            List<CategoryBreakdownItem> categories,
            List<TopExpenseItem> expenses
    ) {
        return new SummaryData(
                10L,
                fromDate,
                toDate,
                new BigDecimal("1000.00"),
                expenses.size(),
                categories,
                expenses
        );
    }

    // Helper: create TopExpenseItem.
    private TopExpenseItem createExpense(
            Long id,
            String description,
            BigDecimal amount,
            String mainCategory,
            String subCategory
    ) {
        return new TopExpenseItem(
                id,
                description,
                amount,
                fromDate,
                subCategory,
                mainCategory,
                subCategory
        );
    }

    // Helper: create CategoryBreakdownItem.
    private CategoryBreakdownItem createCategory(
            Long id,
            String name,
            String total,
            String percentage,
            long count
    ) {
        return new CategoryBreakdownItem(
                id,
                name,
                "#123456",
                new BigDecimal(total),
                new BigDecimal(percentage),
                count
        );
    }

    // Helper: retrieve CSV content stored by FileStorageService.
    private String captureStoredCsv() {
        ArgumentCaptor<byte[]> captor =
                ArgumentCaptor.forClass(byte[].class);

        verify(fileStorageService).store(
                anyString(),
                captor.capture()
        );

        return new String(
                captor.getValue(),
                StandardCharsets.UTF_8
        );
    }
}
