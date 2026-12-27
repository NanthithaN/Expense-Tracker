
package com.expensetracker.entity;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;

import static org.junit.jupiter.api.Assertions.*;

class FinancialSettingTest {

    @Test
    void protectedConstructorTest() throws Exception {
        Constructor<FinancialSetting> constructor =
                FinancialSetting.class.getDeclaredConstructor();

        constructor.setAccessible(true);

        FinancialSetting setting = constructor.newInstance();

        assertNotNull(setting);
    }
}
