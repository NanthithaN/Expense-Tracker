
package com.expensetracker.strategy;

import com.expensetracker.entity.Rule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CategorizationStrategyTest {

    @Test
    void strategyContractTest() {
        CategorizationStrategy strategy = (description, rules) ->
                CategorizationResult.noMatch();

        CategorizationResult result =
                strategy.match("Lunch at restaurant", List.of());

        assertNotNull(result);
        assertFalse(result.matched());
    }

    @Test
    void strategyReceivesDescriptionAndRulesTest() {
        List<Rule> rules = List.of();

        CategorizationStrategy strategy = (description, activeRules) -> {
            assertEquals("Shopping", description);
            assertSame(rules, activeRules);
            return CategorizationResult.noMatch();
        };

        CategorizationResult result =
                strategy.match("Shopping", rules);

        assertFalse(result.matched());
    }
}
