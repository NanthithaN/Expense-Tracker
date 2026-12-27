package com.expensetracker.security;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityClassesTest {

    @Test
    void customUserDetailsAndServiceWork() {
        User u = new User("Alice", "alice@test.com", "hash", Role.ADMIN);
        CustomUserDetails details = new CustomUserDetails(u);
        assertEquals("Alice", details.getName());
        assertEquals("alice@test.com", details.getEmail());
        assertEquals("alice@test.com", details.getUsername());
        assertEquals("hash", details.getPassword());
        assertEquals(Role.ADMIN, details.getRole());
        assertTrue(details.isAccountNonExpired());
        assertTrue(details.isAccountNonLocked());
        assertTrue(details.isCredentialsNonExpired());
        assertTrue(details.isEnabled());
        assertEquals(1, details.getAuthorities().size());

        UserRepository repo = mock(UserRepository.class);
        when(repo.findByEmailIgnoreCase("alice@test.com")).thenReturn(Optional.of(u));
        when(repo.findByEmailIgnoreCase("none@test.com")).thenReturn(Optional.empty());
        CustomUserDetailsService service = new CustomUserDetailsService(repo);
        assertEquals("alice@test.com", service.loadUserByUsername("alice@test.com").getUsername());
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("none@test.com"));
    }
}
