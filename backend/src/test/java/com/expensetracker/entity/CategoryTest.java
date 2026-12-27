
package com.expensetracker.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Constructor;
class CategoryTest {

    @Test
    void constructorAndGettersTest() {
        User owner = new User("Admin", "admin@gmail.com", "pass", Role.ADMIN);
        Category category = new Category(owner, "Food", "#2563EB");

        assertEquals(owner, category.getOwner());
        assertEquals("Food", category.getName());
        assertEquals("#2563EB", category.getColor());
        assertNull(category.getParent());
        assertNull(category.getId());
    }

    @Test
    void settersTest() {
        User owner = new User("Admin", "admin@gmail.com", "pass", Role.ADMIN);
        Category parent = new Category(owner, "Food", "#2563EB");
        Category child = new Category(owner, "Lunch", "#FF0000");

        child.setName("Dinner");
        child.setColor("#00FF00");
        child.setParent(parent);

        assertEquals("Dinner", child.getName());
        assertEquals("#00FF00", child.getColor());
        assertEquals(parent, child.getParent());
    }

    @Test
void protectedConstructorTest() throws Exception {
    Constructor<Category> constructor =
            Category.class.getDeclaredConstructor();

    constructor.setAccessible(true);

    Category category = constructor.newInstance();

    assertNotNull(category);
}
}
