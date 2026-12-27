package com.expensetracker.entity;

import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ExpenseTest {

    // Creates Expense using its protected constructor
    private Expense createEmptyExpense() throws Exception {
        Constructor<Expense> constructor =
                Expense.class.getDeclaredConstructor();

        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    // Sets private fields for testing
    private void setField(
            Object object,
            String fieldName,
            Object value
    ) throws Exception {

        Field field = object.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(object, value);
    }

    // Tests parameterized constructor and getters
    @Test
    void constructorAndGettersTest() {

        User owner = new User(
                "User", "user@gmail.com", "pass", Role.USER
        );

        Category category = new Category(
                owner, "Food", "#2563EB"
        );

        Rule rule = new Rule(
                owner, "uber", category, true
        );

        Expense expense = new Expense(
                owner,
                "Lunch",
                new BigDecimal("150.00"),
                LocalDate.now(),
                category,
                CategorySource.RULE,
                rule
        );

        assertNull(expense.getId());
        assertEquals(owner, expense.getOwner());
        assertEquals("Lunch", expense.getDescription());
        assertEquals(new BigDecimal("150.00"), expense.getAmount());
        assertEquals("INR", expense.getCurrency());
        assertEquals(LocalDate.now(), expense.getSpentOn());
        assertEquals(category, expense.getCategory());
        assertEquals(CategorySource.RULE, expense.getSetBy());
        assertEquals(rule, expense.getRule());
        assertFalse(expense.isApproved());
        assertNotNull(expense.getCreatedAt());
    }

    // Tests protected constructor and field initializers
    @Test
    void protectedConstructorAndDefaultValuesTest() throws Exception {

        Expense expense = createEmptyExpense();

        assertNotNull(expense);
        assertEquals("INR", expense.getCurrency());
        assertEquals(CategorySource.USER, expense.getSetBy());
        assertFalse(expense.isApproved());
        assertNull(expense.getCreatedAt());
    }

    // Tests setters and getters
    @Test
    void settersTest() {

        User owner = new User(
                "User", "user@gmail.com", "pass", Role.USER
        );

        Category category = new Category(
                owner, "Food", "#2563EB"
        );

        Expense expense = new Expense(
                owner,
                "Lunch",
                BigDecimal.TEN,
                LocalDate.now(),
                null,
                CategorySource.USER,
                null
        );

        Rule rule = new Rule(
                owner, "food", category, true
        );

        expense.setDescription("Dinner");
        expense.setAmount(new BigDecimal("250.00"));
        expense.setSpentOn(LocalDate.of(2026, 12, 20));
        expense.setCategory(category);
        expense.setSetBy(CategorySource.RULE);
        expense.setRule(rule);
        expense.setApproved(true);

        assertEquals("Dinner", expense.getDescription());
        assertEquals(new BigDecimal("250.00"), expense.getAmount());
        assertEquals(
                LocalDate.of(2026, 12, 20),
                expense.getSpentOn()
        );
        assertEquals(category, expense.getCategory());
        assertEquals(CategorySource.RULE, expense.getSetBy());
        assertEquals(rule, expense.getRule());
        assertTrue(expense.isApproved());
    }

    // Tests table name and both configured indexes
    @Test
    void tableAndIndexConfigurationTest() {

        Table table = Expense.class.getAnnotation(Table.class);

        assertNotNull(table);
        assertEquals("expense", table.name());

        assertEquals(2, table.indexes().length);

        assertEquals(
                "idx_expense_owner_spent_on",
                table.indexes()[0].name()
        );

        assertEquals(
                "owner_id, spent_on",
                table.indexes()[0].columnList()
        );

        assertEquals(
                "idx_expense_owner_category",
                table.indexes()[1].name()
        );

        assertEquals(
                "owner_id, category_id",
                table.indexes()[1].columnList()
        );
    }

    // Branch 1: createdAt is null
    // Branch 2: currency is null
    @Test
    void onCreateSetsDefaultValuesTest() throws Exception {

        Expense expense = createEmptyExpense();

        // Force currency to null to cover its null branch
        setField(expense, "currency", null);

        expense.onCreate();

        assertNotNull(expense.getCreatedAt());
        assertEquals("INR", expense.getCurrency());
    }

    // Both conditions are false:
    // createdAt is not null and currency is not null
    @Test
    void onCreatePreservesExistingValuesTest() throws Exception {

        Expense expense = createEmptyExpense();

        Instant existingTime =
                Instant.parse("2026-01-01T10:00:00Z");

        setField(expense, "createdAt", existingTime);
        setField(expense, "currency", "USD");

        expense.onCreate();

        assertEquals(existingTime, expense.getCreatedAt());
        assertEquals("USD", expense.getCurrency());
    }

    // createdAt is null, but currency is already initialized
    @Test
    void onCreateSetsOnlyCreatedAtTest() throws Exception {

        Expense expense = createEmptyExpense();

        expense.onCreate();

        assertNotNull(expense.getCreatedAt());
        assertEquals("INR", expense.getCurrency());
    }

    // createdAt already exists, but currency is null
    @Test
    void onCreateSetsOnlyCurrencyTest() throws Exception {

        Expense expense = createEmptyExpense();

        Instant existingTime =
                Instant.parse("2026-01-01T10:00:00Z");

        setField(expense, "createdAt", existingTime);
        setField(expense, "currency", null);

        expense.onCreate();

        assertEquals(existingTime, expense.getCreatedAt());
        assertEquals("INR", expense.getCurrency());
    }
}