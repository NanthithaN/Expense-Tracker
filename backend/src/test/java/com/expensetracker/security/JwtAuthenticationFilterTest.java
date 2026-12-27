package com.expensetracker.security;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void passesThroughWithoutHeader() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        CustomUserDetailsService uds = mock(CustomUserDetailsService.class);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, uds);
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(new MockHttpServletRequest(), new MockHttpServletResponse(), chain);

        verify(chain).doFilter(any(), any());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void authenticatesWhenTokenValid() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        CustomUserDetailsService uds = mock(CustomUserDetailsService.class);
        CustomUserDetails details = new CustomUserDetails(new User("A", "a@test.com", "pw", Role.USER));
        when(jwtService.isTokenValid("good")).thenReturn(true);
        when(jwtService.extractUsername("good")).thenReturn("a@test.com");
        when(uds.loadUserByUsername("a@test.com")).thenReturn(details);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer good");
        FilterChain chain = mock(FilterChain.class);

        new JwtAuthenticationFilter(jwtService, uds)
                .doFilterInternal(req, new MockHttpServletResponse(), chain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(any(), any());
    }
}
