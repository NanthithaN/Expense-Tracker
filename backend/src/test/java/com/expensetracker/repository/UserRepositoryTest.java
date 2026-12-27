
package com.expensetracker.repository;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    private User user;
    private User anotherUser;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();

        user = new User(
                "Nanthitha",
                "nanthitha@example.com",
                "password123",
                Role.USER
        );

        anotherUser = new User(
                "Janani",
                "janani@example.com",
                "password123",
                Role.USER
        );

        userRepository.save(user);
        userRepository.save(anotherUser);
        userRepository.flush();
    }

    // ---------------- findByEmailIgnoreCase ----------------

    @Test
    void findByEmailIgnoreCaseReturnsUserTest() {
        Optional<User> result =
                userRepository.findByEmailIgnoreCase("nanthitha@example.com");

        assertTrue(result.isPresent());
        assertEquals("Nanthitha", result.get().getName());
    }

    @Test
    void findByEmailIgnoreCaseIgnoresCaseTest() {
        Optional<User> result =
                userRepository.findByEmailIgnoreCase("NANTHITHA@EXAMPLE.COM");

        assertTrue(result.isPresent());
        assertEquals("nanthitha@example.com", result.get().getEmail());
    }

    @Test
    void findByEmailIgnoreCaseReturnsEmptyForUnknownEmailTest() {
        Optional<User> result =
                userRepository.findByEmailIgnoreCase("unknown@example.com");

        assertFalse(result.isPresent());
    }

    // ---------------- existsByEmailIgnoreCase ----------------

    @Test
    void existsByEmailIgnoreCaseReturnsTrueTest() {
        assertTrue(
                userRepository.existsByEmailIgnoreCase("nanthitha@example.com")
        );
    }

    @Test
    void existsByEmailIgnoreCaseIgnoresCaseTest() {
        assertTrue(
                userRepository.existsByEmailIgnoreCase("NANTHITHA@EXAMPLE.COM")
        );
    }

    @Test
    void existsByEmailIgnoreCaseReturnsFalseForUnknownEmailTest() {
        assertFalse(
                userRepository.existsByEmailIgnoreCase("unknown@example.com")
        );
    }

    // ---------------- existsByAssignedCategoryId ----------------

    @Test
    void existsByAssignedCategoryIdReturnsFalseWhenNoCategoryAssignedTest() {
        assertFalse(
                userRepository.existsByAssignedCategoryId(100L)
        );
    }

    // ---------------- existsByAssignedCategoryIdAndIdNot ----------------

    @Test
    void existsByAssignedCategoryIdAndIdNotReturnsFalseWhenNoCategoryAssignedTest() {
        assertFalse(
                userRepository.existsByAssignedCategoryIdAndIdNot(
                        100L,
                        user.getId()
                )
        );
    }
}
