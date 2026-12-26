package com.expensetracker.strategy;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Rule;

public record CategorizationResult(
        boolean matched,
        Rule matchedRule,
        Category category
) {
    public static CategorizationResult noMatch() {
        return new CategorizationResult(false, null, null);
    }

    public static CategorizationResult matched(Rule rule) {
        return new CategorizationResult(true, rule, rule.getCategory());
    }
}
