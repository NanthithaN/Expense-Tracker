package com.expensetracker.unit;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.Rule;
import com.expensetracker.entity.User;
import com.expensetracker.strategy.CategorizationResult;
import com.expensetracker.strategy.KeywordCategorizationStrategy;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KeywordCategorizationStrategyTest {

    private final KeywordCategorizationStrategy strategy = new KeywordCategorizationStrategy();

    @Test
    void matchesUberAndSwiggyCaseInsensitively() {
        User owner = new User("User", "u@test.com", "hash", Role.USER);
        Category travel = new Category(owner, "Travel", "#2563EB");
        Category food = new Category(owner, "Food", "#16A34A");
        List<Rule> rules = List.of(
                new Rule(owner, "uber", travel, true),
                new Rule(owner, "swiggy", food, true)
        );

        CategorizationResult uberResult = strategy.match("Uber to airport", rules);
        assertTrue(uberResult.matched());
        assertEquals("Travel", uberResult.category().getName());

        CategorizationResult swiggyResult = strategy.match("Swiggy team dinner", rules);
        assertTrue(swiggyResult.matched());
        assertEquals("Food", swiggyResult.category().getName());
    }

    @Test
    void ignoresInactiveRulesAndHandlesBlankDescription() {
        User owner = new User("User", "u@test.com", "hash", Role.USER);
        Category travel = new Category(owner, "Travel", "#2563EB");
        List<Rule> rules = List.of(new Rule(owner, "uber", travel, false));

        assertFalse(strategy.match("Uber ride", rules).matched());
        assertFalse(strategy.match("   ", rules).matched());
        assertFalse(strategy.match("Uber ride", List.of()).matched());
    }
}
