package com.expensetracker.security;

import com.expensetracker.config.AppProperties;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET =
            "expense-tracker-test-secret-key-12345678901234567890";

    private static final long EXPIRATION = 3600000L;

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties(
                new AppProperties.Jwt(SECRET, EXPIRATION),
                new AppProperties.Storage("storage"),
                new AppProperties.Mail("test@gmail.com"),
                new AppProperties.Worker(true, 1000, 5, 30, 3),
                new AppProperties.Cors(java.util.List.of("*"))
        );

        jwtService = new JwtService(properties);
    }

    private CustomUserDetails createUserDetails() {
        User user = new User(
                "Test User",
                "test@gmail.com",
                "password123",
                Role.USER
        );

        return new CustomUserDetails(user);
    }

    @Test
    void generateTokenTest() {
        String token = jwtService.generateToken(createUserDetails());

        assertNotNull(token);
        assertFalse(token.isBlank());
        assertTrue(token.split("\\.").length == 3);
    }

    @Test
    void extractUsernameTest() {
        String token = jwtService.generateToken(createUserDetails());

        assertEquals(
                "test@gmail.com",
                jwtService.extractUsername(token)
        );
    }

    @Test
    void isTokenValidForValidTokenTest() {
        String token = jwtService.generateToken(createUserDetails());

        assertTrue(jwtService.isTokenValid(token));
    }

    @Test
    void isTokenValidForExpiredTokenTest() {
        SecretKey key = Keys.hmacShaKeyFor(
                SECRET.getBytes(StandardCharsets.UTF_8)
        );

        Date now = new Date();

        String expiredToken = Jwts.builder()
                .subject("test@gmail.com")
                .issuedAt(new Date(now.getTime() - 10000))
                .expiration(new Date(now.getTime() - 5000))
                .signWith(key)
                .compact();

        assertFalse(jwtService.isTokenValid(expiredToken));
    }

    @Test
    void isTokenValidForInvalidTokenTest() {
        assertFalse(jwtService.isTokenValid("invalid.token.value"));
    }

    @Test
    void isTokenValidForMalformedTokenTest() {
        assertFalse(jwtService.isTokenValid("not-a-jwt"));
    }

    @Test
    void constructorRejectsShortSecretTest() {
        AppProperties properties = new AppProperties(
                new AppProperties.Jwt("short-secret", EXPIRATION),
                null,
                null,
                null,
                null
        );

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new JwtService(properties)
                );

        assertEquals(
                "JWT secret must be at least 32 characters",
                exception.getMessage()
        );
    }

    @Test
    void constructorRejectsNullSecretTest() {
        AppProperties properties = new AppProperties(
                new AppProperties.Jwt(null, EXPIRATION),
                null,
                null,
                null,
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new JwtService(properties)
        );
    }

    @Test
    void getExpirationMsTest() {
        assertEquals(EXPIRATION, jwtService.getExpirationMs());
    }
}