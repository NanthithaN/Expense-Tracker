
package com.expensetracker.strategy;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Rule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class KeywordCategorizationStrategyTest {

    private KeywordCategorizationStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new KeywordCategorizationStrategy();
    }

    private Rule createRule(
            boolean active,
            String keyword,
            Category category
    ) {
        Rule rule = mock(Rule.class);

        when(rule.isActive()).thenReturn(active);
        when(rule.getKeyword()).thenReturn(keyword);
        when(rule.getCategory()).thenReturn(category);

        return rule;
    }

    @Test
    void nullDescriptionTest() {
        CategorizationResult result =
                strategy.match(null, List.of());

        assertFalse(result.matched());
        assertNull(result.matchedRule());
        assertNull(result.category());
    }

    @Test
    void blankDescriptionTest() {
        CategorizationResult result =
                strategy.match("   ", List.of());

        assertFalse(result.matched());
    }

    @Test
    void nullActiveRulesTest() {
        CategorizationResult result =
                strategy.match("Lunch", null);

        assertFalse(result.matched());
    }

    @Test
    void emptyActiveRulesTest() {
        CategorizationResult result =
                strategy.match("Lunch", List.of());

        assertFalse(result.matched());
    }

    @Test
    void inactiveRuleShouldBeSkippedTest() {
        Rule rule = createRule(false, "lunch", mock(Category.class));

        CategorizationResult result =
                strategy.match("Lunch at restaurant", List.of(rule));

        assertFalse(result.matched());
        verify(rule).isActive();
        verify(rule, never()).getKeyword();
    }

    @Test
    void nullKeywordShouldBeSkippedTest() {
        Rule rule = createRule(true, null, mock(Category.class));

        CategorizationResult result =
                strategy.match("Lunch at restaurant", List.of(rule));

        assertFalse(result.matched());
    }

    @Test
    void blankKeywordShouldBeSkippedTest() {
        Rule rule = createRule(true, "   ", mock(Category.class));

        CategorizationResult result =
                strategy.match("Lunch at restaurant", List.of(rule));

        assertFalse(result.matched());
    }

    @Test
    void matchingKeywordTest() {
        Category category = mock(Category.class);
        Rule rule = createRule(true, "lunch", category);

        CategorizationResult result =
                strategy.match("Lunch at restaurant", List.of(rule));

        assertTrue(result.matched());
        assertSame(rule, result.matchedRule());
        assertSame(category, result.category());
    }

    @Test
    void caseInsensitiveMatchingTest() {
        Category category = mock(Category.class);
        Rule rule = createRule(true, "ZOMATO", category);

        CategorizationResult result =
                strategy.match("Payment through Zomato", List.of(rule));

        assertTrue(result.matched());
        assertSame(rule, result.matchedRule());
    }

    @Test
    void commaSeparatedKeywordMatchingTest() {
        Category category = mock(Category.class);
        Rule rule = createRule(
                true,
                "dinner, breakfast, lunch, snack, zomato",
                category
        );

        CategorizationResult result =
                strategy.match("Order from Zomato", List.of(rule));

        assertTrue(result.matched());
        assertSame(rule, result.matchedRule());
        assertSame(category, result.category());
    }

    @Test
    void keywordWithSpacesTest() {
        Category category = mock(Category.class);
        Rule rule = createRule(true, " lunch ", category);

        CategorizationResult result =
                strategy.match("Lunch with friends", List.of(rule));

        assertTrue(result.matched());
    }

    @Test
    void emptyKeywordBetweenCommasShouldBeSkippedTest() {
        Category category = mock(Category.class);
        Rule rule = createRule(true, ", , lunch", category);

        CategorizationResult result =
                strategy.match("Lunch outside", List.of(rule));

        assertTrue(result.matched());
        assertSame(rule, result.matchedRule());
    }

    @Test
    void firstMatchingRuleShouldBeReturnedTest() {
        Category firstCategory = mock(Category.class);
        Category secondCategory = mock(Category.class);

        Rule firstRule = createRule(true, "food", firstCategory);
        Rule secondRule = createRule(true, "food", secondCategory);

        CategorizationResult result =
                strategy.match(
                        "Food purchase",
                        List.of(firstRule, secondRule)
                );

        assertTrue(result.matched());
        assertSame(firstRule, result.matchedRule());
        assertSame(firstCategory, result.category());
    }

    @Test
    void noMatchingKeywordTest() {
        Rule rule = createRule(true, "shopping", mock(Category.class));

        CategorizationResult result =
                strategy.match("Lunch at restaurant", List.of(rule));

        assertFalse(result.matched());
        assertNull(result.matchedRule());
        assertNull(result.category());
    }

    @Test
    void multipleNonMatchingRulesTest() {
        Rule firstRule = createRule(false, "lunch", mock(Category.class));
        Rule secondRule = createRule(true, "shopping", mock(Category.class));

        CategorizationResult result =
                strategy.match(
                        "Dinner at restaurant",
                        List.of(firstRule, secondRule)
                );

        assertFalse(result.matched());
    }
}
