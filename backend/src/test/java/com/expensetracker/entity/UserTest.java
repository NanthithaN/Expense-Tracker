
package com.expensetracker.entity;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class UserTest {

    private User createEmptyUser() throws Exception {
        Constructor<User> constructor =
                User.class.getDeclaredConstructor();

        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    @Test
    void constructorAndGettersTest() {
        User user = new User(
                "Test User", "test@gmail.com",
                "password123", Role.USER
        );

        assertNull(user.getId());
        assertEquals("Test User", user.getName());
        assertEquals("test@gmail.com", user.getEmail());
        assertEquals("password123", user.getPassword());
        assertEquals(Role.USER, user.getRole());
        assertNull(user.getAssignedCategory());
        assertNotNull(user.getCreatedAt());
    }

    @Test
    void protectedConstructorTest() throws Exception {
        User user = createEmptyUser();

        assertNotNull(user);
        assertNull(user.getCreatedAt());
    }

    @Test
    void settersTest() {
        User user = new User(
                "Test User", "test@gmail.com",
                "password123", Role.USER
        );

        Category category = new Category(
                user, "Food", "#2563EB"
        );

        user.setName("Updated User");
        user.setEmail("updated@gmail.com");
        user.setPassword("newpassword");
        user.setRole(Role.ADMIN);
        user.setAssignedCategory(category);

        assertEquals("Updated User", user.getName());
        assertEquals("updated@gmail.com", user.getEmail());
        assertEquals("newpassword", user.getPassword());
        assertEquals(Role.ADMIN, user.getRole());
        assertEquals(category, user.getAssignedCategory());
    }

    @Test
    void onCreateNormalizesEmailAndSetsCreatedAtTest() {
        User user = new User(
                "Test User", "TEST@GMAIL.COM",
                "password123", Role.USER
        );

        user.onCreate();

        assertNotNull(user.getCreatedAt());
        assertEquals("test@gmail.com", user.getEmail());
    }


    @Test
void onCreateSetsCreatedAtWhenNullTest() throws Exception {
    User user = createEmptyUser();

    assertNull(user.getCreatedAt());

    user.onCreate();

    assertNotNull(user.getCreatedAt());
}

@Test
void onCreatePreservesExistingCreatedAtTest() throws Exception {
    User user = createEmptyUser();

    Instant existingTime =
            Instant.parse("2026-01-01T10:00:00Z");

    Field field = User.class.getDeclaredField("createdAt");
    field.setAccessible(true);
    field.set(user, existingTime);

    user.onCreate();

    assertEquals(existingTime, user.getCreatedAt());
}
    
}
