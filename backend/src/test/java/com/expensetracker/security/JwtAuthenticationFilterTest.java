package com.expensetracker.security;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {

    private JwtService jwtService;
    private CustomUserDetailsService userDetailsService;
    private JwtAuthenticationFilter filter;

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private MockFilterChain filterChain;

    @BeforeEach
    void setUp() {
        jwtService = mock(JwtService.class);
        userDetailsService = mock(CustomUserDetailsService.class);

        filter = new JwtAuthenticationFilter(
                jwtService,
                userDetailsService
        );

        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        filterChain = new MockFilterChain();

        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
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
    void missingAuthorizationHeaderTest()
            throws ServletException, IOException {

        filter.doFilter(request, response, filterChain);

        verifyNoInteractions(jwtService, userDetailsService);
        assertNull(
                SecurityContextHolder.getContext().getAuthentication()
        );
        assertNotNull(filterChain.getRequest());
    }

    @Test
    void authorizationHeaderWithoutBearerPrefixTest()
            throws ServletException, IOException {

        request.addHeader("Authorization", "Basic abc123");

        filter.doFilter(request, response, filterChain);

        verifyNoInteractions(jwtService, userDetailsService);
        assertNull(
                SecurityContextHolder.getContext().getAuthentication()
        );
        assertNotNull(filterChain.getRequest());
    }

    @Test
    void invalidTokenTest()
            throws ServletException, IOException {

        request.addHeader("Authorization", "Bearer invalid-token");

        when(jwtService.isTokenValid("invalid-token"))
                .thenReturn(false);

        filter.doFilter(request, response, filterChain);

        verify(jwtService).isTokenValid("invalid-token");
        verify(jwtService, never()).extractUsername(anyString());
        verifyNoInteractions(userDetailsService);

        assertNull(
                SecurityContextHolder.getContext().getAuthentication()
        );
        assertNotNull(filterChain.getRequest());
    }

    @Test
    void validTokenAuthenticatesUserTest()
            throws ServletException, IOException {

        CustomUserDetails userDetails = createUserDetails();

        request.addHeader("Authorization", "Bearer valid-token");

        when(jwtService.isTokenValid("valid-token"))
                .thenReturn(true);

        when(jwtService.extractUsername("valid-token"))
                .thenReturn("test@gmail.com");

        when(userDetailsService.loadUserByUsername("test@gmail.com"))
                .thenReturn(userDetails);

        filter.doFilter(request, response, filterChain);

        var authentication =
                SecurityContextHolder.getContext().getAuthentication();

        assertNotNull(authentication);
        assertEquals(userDetails, authentication.getPrincipal());
        assertTrue(authentication.isAuthenticated());

        verify(jwtService).isTokenValid("valid-token");
        verify(jwtService).extractUsername("valid-token");
        verify(userDetailsService)
                .loadUserByUsername("test@gmail.com");

        assertNotNull(filterChain.getRequest());
    }

    @Test
    void existingAuthenticationDoesNotAuthenticateAgainTest()
            throws ServletException, IOException {

        var existingAuthentication =
                new UsernamePasswordAuthenticationToken(
                        "existing-user",
                        null
                );

        SecurityContextHolder.getContext()
                .setAuthentication(existingAuthentication);

        request.addHeader("Authorization", "Bearer valid-token");

        when(jwtService.isTokenValid("valid-token"))
                .thenReturn(true);

        filter.doFilter(request, response, filterChain);

        assertSame(
                existingAuthentication,
                SecurityContextHolder.getContext().getAuthentication()
        );

        verify(jwtService).isTokenValid("valid-token");
        verify(jwtService, never()).extractUsername(anyString());
        verifyNoInteractions(userDetailsService);

        assertNotNull(filterChain.getRequest());
    }
}