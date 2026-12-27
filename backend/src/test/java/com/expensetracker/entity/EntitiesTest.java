package com.expensetracker.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class EntitiesTest {

    @Test
    void userLifecycleAndSetters() {
        User u = new User("Alice", "ALICE@TEST.COM", "pw", Role.USER);
        assertEquals("alice@test.com", u.getEmail());
        u.setName("Bob");
        u.setEmail("BOB@TEST.COM");
        u.setPassword("pw2");
        u.setRole(Role.ADMIN);
        Category cat = new Category(u, "Food", "#111111");
        u.setAssignedCategory(cat);
        u.onCreate();
        assertEquals("bob@test.com", u.getEmail());
        assertEquals(Role.ADMIN, u.getRole());
        assertEquals(cat, u.getAssignedCategory());
        assertNotNull(u.getCreatedAt());
    }

    @Test
    void categoryRuleExpenseSummaryJobAndSetting() {
        User u = new User("Alice", "a@test.com", "pw", Role.USER);
        Category main = new Category(u, "Food", "#111111");
        Category sub = new Category(u, "Lunch", "#222222");
        sub.setParent(main);
        sub.setName("Dinner");
        sub.setColor("#333333");
        assertEquals(main, sub.getParent());
        assertEquals("Dinner", sub.getName());
        assertEquals("#333333", sub.getColor());

        Rule r = new Rule(u, "lunch", sub, true);
        r.setKeyword("dinner");
        r.setCategory(main);
        r.setActive(false);
        assertEquals("dinner", r.getKeyword());
        assertFalse(r.isActive());

        Expense e = new Expense(u, "Meal", new BigDecimal("100.00"), LocalDate.now(), sub, CategorySource.RULE, r);
        e.onCreate();
        e.setDescription("Meal2");
        e.setAmount(new BigDecimal("200.00"));
        e.setSpentOn(LocalDate.now());
        e.setCategory(main);
        e.setSetBy(CategorySource.USER);
        e.setRule(null);
        e.setApproved(true);
        assertTrue(e.isApproved());
        assertEquals("INR", e.getCurrency());

        SummaryJob j = new SummaryJob(u, LocalDate.now(), LocalDate.now(), DeliveryMethod.CSV);
        j.onCreate();
        j.setStatus(JobStatus.FAILED);
        j.setFileKey("k");
        j.setLastError("err");
        j.setErrorHistory("hist");
        j.setAttemptCount(5);
        j.setNextAttemptAt(Instant.now());
        j.setLockedUntil(Instant.now());
        j.setLockedBy("w1");
        j.setFinishedAt(Instant.now());
        assertEquals(JobStatus.FAILED, j.getStatus());

        FinancialSetting fs = new FinancialSetting("TOTAL_INCOME", new BigDecimal("1000.00"));
        fs.setAmount(new BigDecimal("2000.00"));
        assertEquals("TOTAL_INCOME", fs.getSettingKey());
        assertEquals(new BigDecimal("2000.00"), fs.getAmount());
    }
}
