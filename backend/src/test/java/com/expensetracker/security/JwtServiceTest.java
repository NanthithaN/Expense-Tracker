package com.expensetracker.security;

import com.expensetracker.config.AppProperties;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService(String secret) {
        AppProperties props = new AppProperties(
                new AppProperties.Jwt(secret, 60000L),
                new AppProperties.Storage("./target/tmp"),
                new AppProperties.Mail("from@test.com"),
                new AppProperties.Worker(true, 2000, 10, 60, 5),
                new AppProperties.Cors(List.of("*"))
        );
        return new JwtService(props);
    }

    @Test
    void rejectsShortOrNullSecret() {
        assertThrows(IllegalArgumentException.class, () -> jwtService("short"));
        assertThrows(IllegalArgumentException.class, () -> jwtService(null));
    }

    @Test
    void generatesAndValidatesToken() {
        JwtService service = jwtService("this-is-a-very-long-test-jwt-secret-key-123");
        CustomUserDetails user = new CustomUserDetails(new User("A", "a@test.com", "pw", Role.USER));
        String token = service.generateToken(user);

        assertTrue(service.isTokenValid(token));
        assertEquals("a@test.com", service.extractUsername(token));
        assertEquals(60000L, service.getExpirationMs());
        assertFalse(service.isTokenValid("invalid.token.here"));
    }
}
