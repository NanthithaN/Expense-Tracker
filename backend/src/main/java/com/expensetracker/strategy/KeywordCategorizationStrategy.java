package com.expensetracker.strategy;

import com.expensetracker.entity.Rule;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
public class KeywordCategorizationStrategy implements CategorizationStrategy {

    @Override
    public CategorizationResult match(String description, List<Rule> activeRules) {
        if (description == null || description.isBlank() || activeRules == null || activeRules.isEmpty()) {
            return CategorizationResult.noMatch();
        }
        String normalizedDescription = description.toLowerCase(Locale.ROOT);
        for (Rule rule : activeRules) {
            if (!rule.isActive() || rule.getKeyword() == null || rule.getKeyword().isBlank()) {
                continue;
            }
            // Support comma-separated keyword lists (e.g. "dinner, breakfast, lunch, snack, zomato")
            String[] keywords = rule.getKeyword().split(",");
            for (String kw : keywords) {
                String normalizedKeyword = kw.trim().toLowerCase(Locale.ROOT);
                if (!normalizedKeyword.isEmpty() && normalizedDescription.contains(normalizedKeyword)) {
                    return CategorizationResult.matched(rule);
                }
            }
        }
        return CategorizationResult.noMatch();
    }
}
