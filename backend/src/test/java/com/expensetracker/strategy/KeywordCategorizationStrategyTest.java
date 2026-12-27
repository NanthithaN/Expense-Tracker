package com.expensetracker.strategy;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.Rule;
import com.expensetracker.entity.User;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KeywordCategorizationStrategyTest {

    private final KeywordCategorizationStrategy strategy = new KeywordCategorizationStrategy();

    @Test
    void matchesCommaSeparatedKeywordsCaseInsensitively() {
        User owner = new User("User", "u@test.com", "hash", Role.USER);
        Category food = new Category(owner, "Food", "#16A34A");
        List<Rule> rules = List.of(new Rule(owner, "dinner, breakfast, lunch, swiggy", food, true));

        CategorizationResult r = strategy.match("Swiggy team DINNER", rules);
        assertTrue(r.matched());
        assertEquals("Food", r.category().getName());
    }

    @Test
    void handlesNullBlankInactiveAndNoMatch() {
        User owner = new User("User", "u@test.com", "hash", Role.USER);
        Category travel = new Category(owner, "Travel", "#2563EB");
        List<Rule> rules = List.of(
                new Rule(owner, "uber", travel, false),
                new Rule(owner, "   ", travel, true)
        );
        assertFalse(strategy.match(null, rules).matched());
        assertFalse(strategy.match("  ", rules).matched());
        assertFalse(strategy.match("Uber ride", null).matched());
        assertFalse(strategy.match("Uber ride", List.of()).matched());
        assertFalse(strategy.match("Uber ride", rules).matched());
    }
}
