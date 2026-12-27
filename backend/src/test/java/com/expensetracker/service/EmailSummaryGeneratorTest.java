
package com.expensetracker.service;

import com.expensetracker.dto.DashboardDtos.CategoryBreakdownItem;
import com.expensetracker.dto.DashboardDtos.TopExpenseItem;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;
import com.expensetracker.integration.EmailService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailSummaryGeneratorTest {

    @Mock
    private SummaryCalculator summaryCalculator;

    @Mock
    private EmailService emailService;

    @Mock
    private SummaryJob job;

    @Mock
    private User owner;

    private EmailSummaryGenerator generator;

    private final LocalDate fromDate = LocalDate.of(2026, 1, 1);
    private final LocalDate toDate = LocalDate.of(2026, 1, 31);

    @BeforeEach
    void setUp() {
        generator = new EmailSummaryGenerator(
                summaryCalculator,
                emailService
        );
    }

    // 1. Check supported delivery method.
    @Test
    void supportsShouldReturnEmailTest() {
        assertEquals(DeliveryMethod.EMAIL, generator.supports());
    }

    // 2. Check email recipient.
    @Test
    void shouldSendEmailToJobOwnerTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        deliverAndCapture(data);

        verify(emailService).sendSummaryEmail(
                eq("user@gmail.com"),
                anyString(),
                anyString(),
                anyString()
        );
    }

    // 3. Check email subject.
    @Test
    void shouldGenerateCorrectEmailSubjectTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        EmailCapture email = deliverAndCapture(data);

        assertEquals(
                "Expense Summary: 2026-01-01 to 2026-01-31",
                email.subject()
        );
    }

    // 4. Check summary heading and period.
    @Test
    void shouldGenerateSummaryHeadingAndPeriodTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        EmailCapture email = deliverAndCapture(data);

        assertTrue(email.text().contains("Expense Summary (INR)"));
        assertTrue(email.text().contains(
                "Period: 2026-01-01 to 2026-01-31"
        ));
    }

    // 5. Check total spending and expense count.
    @Test
    void shouldIncludeTotalSpendingAndExpenseCountTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        EmailCapture email = deliverAndCapture(data);

        assertTrue(email.text().contains("Total Spending: INR 1000.00"));
        assertTrue(email.text().contains("Total Expenses: 0"));
    }

    // 6. Check category breakdown.
    @Test
    void shouldIncludeCategoryBreakdownTest() {
        List<CategoryBreakdownItem> categories = List.of(
                createCategory(
                        1L,
                        "Food",
                        "500.00",
                        "50.00",
                        5L
                ),
                createCategory(
                        2L,
                        "Travel",
                        "500.00",
                        "50.00",
                        3L
                )
        );

        SummaryData data = createSummaryData(categories, List.of());

        EmailCapture email = deliverAndCapture(data);

        assertTrue(email.text().contains("Category Breakdown:"));

        assertTrue(email.text().contains(
                "- Food | Count: 5 | Total: INR 500.00 (50.00%)"
        ));

        assertTrue(email.text().contains(
                "- Travel | Count: 3 | Total: INR 500.00 (50.00%)"
        ));
    }

    // 7. Check top expense details.
    @Test
    void shouldIncludeTopExpenseDetailsTest() {
        List<TopExpenseItem> expenses = List.of(
                createExpense(
                        1L,
                        "Lunch",
                        new BigDecimal("250.00"),
                        "Food",
                        "Restaurants"
                )
        );

        SummaryData data = createSummaryData(List.of(), expenses);

        EmailCapture email = deliverAndCapture(data);

        assertTrue(email.text().contains("Top Five Expenses:"));

        assertTrue(email.text().contains(
                "- 2026-01-01 | Food / Restaurants | Lunch | INR 250.00"
        ));
    }

    // 8. Check that only five expenses are included.
    @Test
    void shouldLimitTopExpensesToFiveTest() {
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

        EmailCapture email = deliverAndCapture(data);

        String topFiveSection = email.text().substring(
                email.text().indexOf("Top Five Expenses:")
        );

        for (int i = 1; i <= 5; i++) {
            assertTrue(topFiveSection.contains("Expense" + i));
        }

        assertFalse(topFiveSection.contains("Expense6"));
    }

    // 9. Check HTML escaping of special characters.
    @Test
    void shouldEscapeHtmlSpecialCharactersTest() {
        List<CategoryBreakdownItem> categories = List.of(
                createCategory(
                        1L,
                        "Food & <Drinks>",
                        "100.00",
                        "100.00",
                        1L
                )
        );

        SummaryData data = createSummaryData(categories, List.of());

        EmailCapture email = deliverAndCapture(data);

        assertTrue(email.html().contains(
                "Food &amp; &lt;Drinks&gt;"
        ));

        assertFalse(email.html().contains("Food & <Drinks>"));
    }

    // 10. Check plaintext remains unescaped.
    @Test
    void shouldKeepPlainTextUnescapedTest() {
        List<CategoryBreakdownItem> categories = List.of(
                createCategory(
                        1L,
                        "Food & <Drinks>",
                        "100.00",
                        "100.00",
                        1L
                )
        );

        SummaryData data = createSummaryData(categories, List.of());

        EmailCapture email = deliverAndCapture(data);

        assertTrue(email.text().contains("Food & <Drinks>"));
        assertFalse(email.text().contains("&amp;"));
    }

    // 11. Check HTML email wrapper.
    @Test
    void shouldGenerateHtmlEmailWrapperTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        EmailCapture email = deliverAndCapture(data);

        assertTrue(email.html().startsWith(
                "<pre style=\"font-family:monospace;\">"
        ));

        assertTrue(email.html().endsWith("</pre>"));
    }

    // 12. Check empty category and expense lists.
    @Test
    void shouldHandleEmptyListsTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        EmailCapture email = deliverAndCapture(data);

        assertTrue(email.text().contains("Category Breakdown:"));
        assertTrue(email.text().contains("Top Five Expenses:"));

        assertFalse(email.text().contains("- null |"));
        assertFalse(email.text().contains("Expense1"));
    }

    // 13. Check email service is called exactly once.
    @Test
    void shouldSendEmailExactlyOnceTest() {
        SummaryData data = createSummaryData(List.of(), List.of());

        deliverAndCapture(data);

        verify(emailService, times(1)).sendSummaryEmail(
                anyString(),
                anyString(),
                anyString(),
                anyString()
        );
    }

    // Helper: prepare mocked job and owner.
    private void prepareJob() {
        when(job.getOwner()).thenReturn(owner);
        when(owner.getEmail()).thenReturn("user@gmail.com");
    }

    // Helper: deliver email and capture all arguments.
    private EmailCapture deliverAndCapture(SummaryData data) {
        prepareJob();

        String result = generator.deliver(job, data);

        assertNull(result);

        ArgumentCaptor<String> recipientCaptor =
                ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<String> subjectCaptor =
                ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<String> htmlCaptor =
                ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<String> textCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(emailService).sendSummaryEmail(
                recipientCaptor.capture(),
                subjectCaptor.capture(),
                htmlCaptor.capture(),
                textCaptor.capture()
        );

        return new EmailCapture(
                recipientCaptor.getValue(),
                subjectCaptor.getValue(),
                htmlCaptor.getValue(),
                textCaptor.getValue()
        );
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

    // Captured email details.
    private record EmailCapture(
            String recipient,
            String subject,
            String html,
            String text
    ) {}
}
