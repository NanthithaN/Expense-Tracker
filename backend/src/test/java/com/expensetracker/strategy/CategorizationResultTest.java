
package com.expensetracker.strategy;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Rule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CategorizationResultTest {

    @Test
    void noMatchTest() {
        CategorizationResult result = CategorizationResult.noMatch();

        assertNotNull(result);
        assertFalse(result.matched());
        assertNull(result.matchedRule());
        assertNull(result.category());
    }

    @Test
    void matchedTest() {
        Rule rule = mock(Rule.class);
        Category category = mock(Category.class);

        when(rule.getCategory()).thenReturn(category);

        CategorizationResult result =
                CategorizationResult.matched(rule);

        assertNotNull(result);
        assertTrue(result.matched());
        assertSame(rule, result.matchedRule());
        assertSame(category, result.category());

        verify(rule).getCategory();
    }

    @Test
    void recordAccessorTest() {
        Rule rule = mock(Rule.class);
        Category category = mock(Category.class);

        CategorizationResult result =
                new CategorizationResult(true, rule, category);

        assertTrue(result.matched());
        assertSame(rule, result.matchedRule());
        assertSame(category, result.category());
    }

    @Test
    void noMatchRecordTest() {
        CategorizationResult result =
                new CategorizationResult(false, null, null);

        assertFalse(result.matched());
        assertNull(result.matchedRule());
        assertNull(result.category());
    }
}
