
package com.expensetracker.security;

import com.expensetracker.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {

    private SecurityConfig securityConfig;
    private JwtAuthenticationFilter jwtAuthenticationFilter;
    private AppProperties appProperties;
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        jwtAuthenticationFilter = mock(JwtAuthenticationFilter.class);
        objectMapper = new ObjectMapper();

        appProperties = new AppProperties(
                new AppProperties.Jwt(
                        "expense-tracker-test-secret-12345678901234567890",
                        3600000
                ),
                new AppProperties.Storage("storage"),
                new AppProperties.Mail("test@gmail.com"),
                new AppProperties.Worker(true, 1000, 5, 30, 3),
                new AppProperties.Cors(
                        List.of(
                                "http://localhost:3000",
                                "http://localhost:5173"
                        )
                )
        );

        securityConfig = new SecurityConfig(
                jwtAuthenticationFilter,
                appProperties,
                objectMapper
        );
    }

    @Test
    void passwordEncoderBeanTest() {
        PasswordEncoder encoder = securityConfig.passwordEncoder();

        assertNotNull(encoder);

        String rawPassword = "password123";
        String encodedPassword = encoder.encode(rawPassword);

        assertNotEquals(rawPassword, encodedPassword);
        assertTrue(encoder.matches(rawPassword, encodedPassword));
        assertFalse(encoder.matches("wrongpassword", encodedPassword));
    }

    @Test
    void authenticationManagerBeanTest() throws Exception {
        AuthenticationConfiguration configuration =
                mock(AuthenticationConfiguration.class);

        AuthenticationManager expectedManager =
                mock(AuthenticationManager.class);

        when(configuration.getAuthenticationManager())
                .thenReturn(expectedManager);

        AuthenticationManager actualManager =
                securityConfig.authenticationManager(configuration);

        assertSame(expectedManager, actualManager);

        verify(configuration).getAuthenticationManager();
    }

    @Test
    void corsConfigurationSourceTest() {
        CorsConfigurationSource source =
                securityConfig.corsConfigurationSource();

        assertNotNull(source);

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.setRequestURI("/api/expenses");

        CorsConfiguration cors =
                source.getCorsConfiguration(request);

        assertNotNull(cors);

        assertEquals(
                List.of(
                        "http://localhost:3000",
                        "http://localhost:5173"
                ),
                cors.getAllowedOrigins()
        );

        assertEquals(
                List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"),
                cors.getAllowedMethods()
        );

        assertEquals(
                List.of("Authorization", "Content-Type"),
                cors.getAllowedHeaders()
        );

        assertTrue(cors.getAllowCredentials());
    }

    @Test
    void corsConfigurationWithDifferentRequestPathsTest() {
        CorsConfigurationSource source =
                securityConfig.corsConfigurationSource();

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.setRequestURI("/api/admin/users");

        CorsConfiguration cors =
                source.getCorsConfiguration(request);

        assertNotNull(cors);
        assertTrue(cors.getAllowedOrigins().contains(
                "http://localhost:3000"
        ));
    }

    @Test
    void securityFilterChainBeanTest() {
        SecurityFilterChain filterChain =
                applicationContext.getBean(SecurityFilterChain.class);

        assertNotNull(filterChain);
        assertNotNull(filterChain.getFilters());
        assertFalse(filterChain.getFilters().isEmpty());
    }

    // Covers authenticationEntryPoint: HTTP 401
    @Test
    void authenticationEntryPointTest() throws Exception {
        mockMvc.perform(get("/api/expenses"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/json"
                ))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString(
                                "Authentication required"
                        )
                ));
    }

    // Covers accessDeniedHandler: HTTP 403
    @Test
    @WithMockUser(roles = "USER")
    void accessDeniedHandlerTest() throws Exception {
        mockMvc.perform(get("/api/admin/test"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/json"
                ))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString(
                                "Access denied"
                        )
                ));
    }
}
