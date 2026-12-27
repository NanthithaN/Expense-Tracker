
package com.expensetracker.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeliveryMethodTest {

    @Test
    void enumValuesTest() {
        assertEquals(2, DeliveryMethod.values().length);
        assertEquals(DeliveryMethod.EMAIL, DeliveryMethod.valueOf("EMAIL"));
        assertEquals(DeliveryMethod.CSV, DeliveryMethod.valueOf("CSV"));
    }
}
