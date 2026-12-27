
package com.expensetracker.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CategorySourceTest {

    @Test
    void enumValuesTest() {
        assertEquals(2, CategorySource.values().length);
        assertEquals(CategorySource.RULE, CategorySource.valueOf("RULE"));
        assertEquals(CategorySource.USER, CategorySource.valueOf("USER"));
    }
}
