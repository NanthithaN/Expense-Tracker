package com.expensetracker.strategy;

import com.expensetracker.entity.Rule;

import java.util.List;

/**
 * Strategy pattern for expense categorization so alternative matching
 * strategies can be added without modifying the main ExpenseService.
 */
public interface CategorizationStrategy {
    CategorizationResult match(String description, List<Rule> activeRules);
}
