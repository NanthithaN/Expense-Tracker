
package com.expensetracker.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Constructor;
class RuleTest {

    @Test
    void constructorAndGettersTest() {
        User owner = new User("User", "user@gmail.com", "pass", Role.USER);
        Category category = new Category(owner, "Travel", "#2563EB");

        Rule rule = new Rule(owner, "uber", category, true);

        assertNull(rule.getId());
        assertEquals(owner, rule.getOwner());
        assertEquals("uber", rule.getKeyword());
        assertEquals(category, rule.getCategory());
        assertTrue(rule.isActive());
    }

    @Test
    void settersTest() {
        User owner = new User("User", "user@gmail.com", "pass", Role.USER);
        Category category = new Category(owner, "Travel", "#2563EB");
        Category newCategory = new Category(owner, "Food", "#FF0000");

        Rule rule = new Rule(owner, "uber", category, true);

        rule.setKeyword("swiggy");
        rule.setCategory(newCategory);
        rule.setActive(false);

        assertEquals("swiggy", rule.getKeyword());
        assertEquals(newCategory, rule.getCategory());
        assertFalse(rule.isActive());
    }

    @Test
void protectedConstructorTest() throws Exception {
    Constructor<Rule> constructor =
            Rule.class.getDeclaredConstructor();

    constructor.setAccessible(true);

    Rule rule = constructor.newInstance();

    assertNotNull(rule);
}
}
