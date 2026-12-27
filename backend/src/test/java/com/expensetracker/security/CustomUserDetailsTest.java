package com.expensetracker.security;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.lang.reflect.Field;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.*;

class CustomUserDetailsTest {

    private User createUser(Role role) {
        return new User(
                "Test User",
                "test@gmail.com",
                "password123",
                role
        );
    }

    private void setId(User user, Long id) throws Exception {
        Field field = User.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(user, id);
    }

    @Test
    void constructorAndGettersTest() throws Exception {
        User user = createUser(Role.USER);
        setId(user, 10L);

        CustomUserDetails details = new CustomUserDetails(user);

        assertEquals(10L, details.getId());
        assertEquals("Test User", details.getName());
        assertEquals("test@gmail.com", details.getEmail());
        assertEquals("password123", details.getPassword());
        assertEquals(Role.USER, details.getRole());
        assertEquals("test@gmail.com", details.getUsername());
    }

    @Test
    void adminAuthoritiesTest() {
        CustomUserDetails details =
                new CustomUserDetails(createUser(Role.ADMIN));

        Collection<? extends GrantedAuthority> authorities =
                details.getAuthorities();

        assertEquals(1, authorities.size());
        assertEquals("ROLE_ADMIN",
                authorities.iterator().next().getAuthority());
    }

    @Test
    void userAuthoritiesTest() {
        CustomUserDetails details =
                new CustomUserDetails(createUser(Role.USER));

        Collection<? extends GrantedAuthority> authorities =
                details.getAuthorities();

        assertEquals(1, authorities.size());
        assertEquals("ROLE_USER",
                authorities.iterator().next().getAuthority());
    }

    @Test
    void accountStatusMethodsReturnTrueTest() {
        CustomUserDetails details =
                new CustomUserDetails(createUser(Role.USER));

        assertTrue(details.isAccountNonExpired());
        assertTrue(details.isAccountNonLocked());
        assertTrue(details.isCredentialsNonExpired());
        assertTrue(details.isEnabled());
    }
}