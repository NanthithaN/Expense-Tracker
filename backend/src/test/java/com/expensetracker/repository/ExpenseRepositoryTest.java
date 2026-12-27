
package com.expensetracker.repository;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.CategorySource;
import com.expensetracker.entity.Expense;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.repository.projection.CategorySpendProjection;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class ExpenseRepositoryTest {

    @Autowired
    private ExpenseRepository expenseRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private User owner;
    private User anotherOwner;

    private Category food;
    private Category travel;
    private Category groceries;

    private final LocalDate today = LocalDate.of(2026, 12, 27);

    @BeforeEach
    void setUp() {

        owner = new User(
                "Test User",
                "test@example.com",
                "password",
                Role.USER
        );

        anotherOwner = new User(
                "Another User",
                "another@example.com",
                "password",
                Role.USER
        );

        entityManager.persist(owner);
        entityManager.persist(anotherOwner);

        food = new Category(owner, "Food", "#FF0000");
        travel = new Category(owner, "Travel", "#00FF00");

        entityManager.persist(food);
        entityManager.persist(travel);

        groceries = new Category(owner, "Groceries", "#0000FF");
        groceries.setParent(food);

        entityManager.persist(groceries);

        entityManager.flush();
        entityManager.clear();
    }

    // --------------------------------------------------
    // FIND BY ID WITH CATEGORY
    // --------------------------------------------------

    @Test
    void findByIdWithCategorySuccessfullyTest() {

        Expense expense = createExpense(
                owner, "Lunch", "250.00", today, food, false
        );

        Optional<Expense> result =
                expenseRepository.findByIdWithCategory(expense.getId());

        assertTrue(result.isPresent());
        assertEquals("Lunch", result.get().getDescription());
        assertEquals("Food", result.get().getCategory().getName());
    }

    @Test
    void findByIdWithCategoryReturnsEmptyWhenNotFoundTest() {

        Optional<Expense> result =
                expenseRepository.findByIdWithCategory(99999L);

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // CURSOR PAGINATION - NORMAL USER
    // --------------------------------------------------

    @Test
    void findCursorPageReturnsExpensesForOwnerTest() {

        createExpense(owner, "Lunch", "200.00", today, food, false);
        createExpense(owner, "Bus", "50.00", today.minusDays(1), travel, false);

        createExpense(
                anotherOwner, "Other expense",
                "500.00", today, food, false
        );

        List<Expense> result = expenseRepository.findCursorPage(
                owner.getId(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(
                e -> e.getOwner().getId().equals(owner.getId())
        ));
    }

    @Test
    void findCursorPageFiltersByDateTest() {

        createExpense(owner, "Today", "100.00", today, food, false);
        createExpense(owner, "Yesterday", "200.00", today.minusDays(1), food, false);

        List<Expense> result = expenseRepository.findCursorPage(
                owner.getId(),
                today,
                today,
                null,
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertEquals(1, result.size());
        assertEquals("Today", result.get(0).getDescription());
    }

    @Test
    void findCursorPageFiltersByCategoryIncludingSubCategoriesTest() {

        createExpense(owner, "Food expense", "100.00", today, food, false);
        createExpense(owner, "Grocery expense", "200.00", today, groceries, false);
        createExpense(owner, "Travel expense", "300.00", today, travel, false);

        List<Expense> result = expenseRepository.findCursorPage(
                owner.getId(),
                null,
                null,
                food.getId(),
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertEquals(2, result.size());
    }

    @Test
    void findCursorPageFiltersByAmountTest() {

        createExpense(owner, "Cheap", "50.00", today, food, false);
        createExpense(owner, "Medium", "150.00", today, food, false);
        createExpense(owner, "Expensive", "500.00", today, food, false);

        List<Expense> result = expenseRepository.findCursorPage(
                owner.getId(),
                null,
                null,
                null,
                new BigDecimal("100.00"),
                new BigDecimal("200.00"),
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertEquals(1, result.size());
        assertEquals("Medium", result.get(0).getDescription());
    }

    @Test
    void findCursorPageFiltersByDescriptionTest() {

        createExpense(owner, "Lunch at hotel", "200.00", today, food, false);
        createExpense(owner, "Bus ticket", "50.00", today, travel, false);

        List<Expense> result = expenseRepository.findCursorPage(
                owner.getId(),
                null,
                null,
                null,
                null,
                null,
                "lunch",
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertEquals(1, result.size());
        assertEquals("Lunch at hotel", result.get(0).getDescription());
    }

    @Test
    void findCursorPageAppliesCursorTest() {

        Expense first = createExpense(
                owner, "First", "100.00", today, food, false
        );

        Expense second = createExpense(
                owner, "Second", "200.00", today, food, false
        );

        Expense third = createExpense(
                owner, "Third", "300.00", today, food, false
        );

        List<Expense> result = expenseRepository.findCursorPage(
                owner.getId(),
                null,
                null,
                null,
                null,
                null,
                null,
                today,
                third.getId(),
                PageRequest.of(0, 10)
        );

        assertEquals(2, result.size());
        assertTrue(result.stream().anyMatch(
                e -> e.getId().equals(first.getId())
        ));
        assertTrue(result.stream().anyMatch(
                e -> e.getId().equals(second.getId())
        ));
    }

    // --------------------------------------------------
    // SUM AND COUNT BY OWNER
    // --------------------------------------------------

    @Test
    void sumAmountByOwnerAndPeriodTest() {

        createExpense(owner, "Lunch", "200.00", today, food, false);
        createExpense(owner, "Travel", "300.00", today, travel, false);
        createExpense(anotherOwner, "Other", "500.00", today, food, false);

        BigDecimal result = expenseRepository.sumAmountByOwnerAndPeriod(
                owner.getId(),
                today,
                today
        );

        assertEquals(0, new BigDecimal("500.00").compareTo(result));
    }

    @Test
    void countByOwnerAndPeriodTest() {

        createExpense(owner, "Lunch", "200.00", today, food, false);
        createExpense(owner, "Travel", "300.00", today, travel, false);
        createExpense(anotherOwner, "Other", "500.00", today, food, false);

        long result = expenseRepository.countByOwnerAndPeriod(
                owner.getId(),
                today,
                today
        );

        assertEquals(2, result);
    }

    // --------------------------------------------------
    // CATEGORY AGGREGATION
    // --------------------------------------------------

    @Test
    void aggregateByCategoryTest() {

        createExpense(owner, "Lunch", "200.00", today, food, false);
        createExpense(owner, "Dinner", "300.00", today, food, false);
        createExpense(owner, "Bus", "100.00", today, travel, false);

        List<CategorySpendProjection> result =
                expenseRepository.aggregateByCategory(
                        owner.getId(),
                        today,
                        today
                );

        assertEquals(2, result.size());

        CategorySpendProjection foodResult = result.stream()
                .filter(item -> item.getCategoryName().equals("Food"))
                .findFirst()
                .orElseThrow();

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(foodResult.getTotalAmount())
        );

        assertEquals(2L, foodResult.getExpenseCount());
        assertEquals(food.getId(), foodResult.getCategoryId());
    }

    @Test
    void aggregateByCategoryHandlesUncategorizedExpensesTest() {

        createExpense(owner, "Uncategorized expense", "150.00",
                today, null, false);

        List<CategorySpendProjection> result =
                expenseRepository.aggregateByCategory(
                        owner.getId(),
                        today,
                        today
                );

        assertEquals(1, result.size());
        assertEquals("Uncategorized", result.get(0).getCategoryName());
        assertEquals(
                0,
                new BigDecimal("150.00").compareTo(result.get(0).getTotalAmount())
        );
    }

    // --------------------------------------------------
    // TOP EXPENSES
    // --------------------------------------------------

    @Test
    void findTopExpensesReturnsHighestAmountsFirstTest() {

        createExpense(owner, "Small", "50.00", today, food, false);
        createExpense(owner, "Large", "500.00", today, food, false);
        createExpense(owner, "Medium", "200.00", today, food, false);

        List<Expense> result = expenseRepository.findTopExpenses(
                owner.getId(),
                today,
                today,
                PageRequest.of(0, 2)
        );

        assertEquals(2, result.size());
        assertEquals("Large", result.get(0).getDescription());
        assertEquals("Medium", result.get(1).getDescription());
    }

    // --------------------------------------------------
    // GLOBAL CURSOR PAGINATION
    // --------------------------------------------------

    @Test
    void findCursorPageGlobalReturnsExpensesFromAllOwnersTest() {

        createExpense(owner, "First", "100.00", today, food, false);
        createExpense(anotherOwner, "Second", "200.00", today, travel, true);

        List<Expense> result = expenseRepository.findCursorPageGlobal(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertEquals(2, result.size());
    }

    @Test
    void findCursorPageGlobalFiltersByUserNameTest() {

        createExpense(owner, "Lunch", "100.00", today, food, false);
        createExpense(anotherOwner, "Dinner", "200.00", today, food, false);

        List<Expense> result = expenseRepository.findCursorPageGlobal(
                null,
                null,
                null,
                "Test User",
                null,
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertEquals(1, result.size());
        assertEquals("Lunch", result.get(0).getDescription());
    }

    @Test
    void findCursorPageGlobalFiltersByApprovalStatusTest() {

        createExpense(owner, "Approved", "100.00", today, food, true);
        createExpense(owner, "Pending", "200.00", today, food, false);

        List<Expense> result = expenseRepository.findCursorPageGlobal(
                null,
                null,
                null,
                null,
                true,
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertEquals(1, result.size());
        assertEquals("Approved", result.get(0).getDescription());
    }

    // --------------------------------------------------
    // CATEGORY EXISTENCE
    // --------------------------------------------------

    @Test
    void existsByCategoryIdReturnsTrueWhenExpensesExistTest() {

        createExpense(owner, "Lunch", "100.00", today, food, false);

        assertTrue(expenseRepository.existsByCategoryId(food.getId()));
    }

    @Test
    void existsByCategoryIdReturnsFalseWhenNoExpensesExistTest() {

        assertFalse(expenseRepository.existsByCategoryId(travel.getId()));
    }

    // --------------------------------------------------
    // GLOBAL SUM AND COUNT
    // --------------------------------------------------

    @Test
    void sumAmountByPeriodIncludesOnlyApprovedExpensesTest() {

        createExpense(owner, "Approved", "200.00", today, food, true);
        createExpense(anotherOwner, "Approved 2", "300.00", today, food, true);
        createExpense(owner, "Pending", "500.00", today, food, false);

        BigDecimal result = expenseRepository.sumAmountByPeriod(
                today,
                today
        );

        assertEquals(0, new BigDecimal("500.00").compareTo(result));
    }

    @Test
    void countByPeriodIncludesOnlyApprovedExpensesTest() {

        createExpense(owner, "Approved", "200.00", today, food, true);
        createExpense(anotherOwner, "Approved 2", "300.00", today, food, true);
        createExpense(owner, "Pending", "500.00", today, food, false);

        long result = expenseRepository.countByPeriod(today, today);

        assertEquals(2, result);
    }

    // --------------------------------------------------
    // GLOBAL CATEGORY AGGREGATION
    // --------------------------------------------------

    @Test
    void aggregateByCategoryGlobalTest() {

        createExpense(owner, "Approved food", "200.00", today, food, true);
        createExpense(anotherOwner, "Approved grocery", "300.00",
                today, groceries, true);
        createExpense(owner, "Pending travel", "500.00",
                today, travel, false);

        List<CategorySpendProjection> result =
                expenseRepository.aggregateByCategoryGlobal(
                        today,
                        today
                );

        assertEquals(1, result.size());
        assertEquals("Food", result.get(0).getCategoryName());

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(result.get(0).getTotalAmount())
        );

        assertEquals(2L, result.get(0).getExpenseCount());
    }

    // --------------------------------------------------
    // CATEGORY TOTALS AND COUNTS
    // --------------------------------------------------

    @Test
    void sumAmountByCategoryAndPeriodIncludesSubCategoriesTest() {

        createExpense(owner, "Food", "200.00", today, food, false);
        createExpense(owner, "Groceries", "300.00", today, groceries, false);
        createExpense(owner, "Travel", "400.00", today, travel, false);

        BigDecimal result =
                expenseRepository.sumAmountByCategoryAndPeriod(
                        food.getId(),
                        today,
                        today
                );

        assertEquals(0, new BigDecimal("500.00").compareTo(result));
    }

    @Test
    void countByCategoryAndPeriodIncludesSubCategoriesTest() {

        createExpense(owner, "Food", "200.00", today, food, false);
        createExpense(owner, "Groceries", "300.00", today, groceries, false);
        createExpense(owner, "Travel", "400.00", today, travel, false);

        long result = expenseRepository.countByCategoryAndPeriod(
                food.getId(),
                today,
                today
        );

        assertEquals(2, result);
    }

    // --------------------------------------------------
    // SINGLE CATEGORY AGGREGATION
    // --------------------------------------------------

    @Test
    void aggregateBySingleCategoryTest() {

        createExpense(owner, "Food", "200.00", today, food, false);
        createExpense(owner, "Groceries", "300.00", today, groceries, false);

        List<CategorySpendProjection> result =
                expenseRepository.aggregateBySingleCategory(
                        food.getId(),
                        today,
                        today
                );

        assertEquals(2, result.size());

        BigDecimal total = result.stream()
                .map(CategorySpendProjection::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(total)
        );
    }

    // --------------------------------------------------
    // TOP EXPENSES BY CATEGORY
    // --------------------------------------------------

    @Test
    void findTopExpensesByCategoryIncludesSubCategoriesTest() {

        createExpense(owner, "Food", "200.00", today, food, false);
        createExpense(owner, "Groceries", "500.00", today, groceries, false);
        createExpense(owner, "Travel", "900.00", today, travel, false);

        List<Expense> result =
                expenseRepository.findTopExpensesByCategory(
                        food.getId(),
                        today,
                        today,
                        PageRequest.of(0, 10)
                );

        assertEquals(2, result.size());
        assertEquals("Groceries", result.get(0).getDescription());
        assertEquals("Food", result.get(1).getDescription());
    }

    // --------------------------------------------------
    // GLOBAL TOP EXPENSES
    // --------------------------------------------------

    @Test
    void findTopExpensesGlobalReturnsApprovedExpensesOnlyTest() {

        createExpense(owner, "Approved", "500.00", today, food, true);
        createExpense(anotherOwner, "Approved 2", "300.00", today, travel, true);
        createExpense(owner, "Pending", "900.00", today, food, false);

        List<Expense> result = expenseRepository.findTopExpensesGlobal(
                today,
                today,
                PageRequest.of(0, 10)
        );

        assertEquals(2, result.size());
        assertEquals("Approved", result.get(0).getDescription());
        assertEquals("Approved 2", result.get(1).getDescription());
    }

    // --------------------------------------------------
    // HELPER
    // --------------------------------------------------

    private Expense createExpense(
            User expenseOwner,
            String description,
            String amount,
            LocalDate spentOn,
            Category category,
            boolean approved
    ) {

        Expense expense = new Expense(
                expenseOwner,
                description,
                new BigDecimal(amount),
                spentOn,
                category,
                CategorySource.USER,
                null
        );

        expense.setApproved(approved);

        entityManager.persist(expense);
        entityManager.flush();

        return expense;
    }
}
