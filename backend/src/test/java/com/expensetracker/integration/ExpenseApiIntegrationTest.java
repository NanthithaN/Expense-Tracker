package com.expensetracker.integration;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExpenseApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private ObjectMapper objectMapper;

    private String user1Token;
    private String user2Token;

    @BeforeEach
    void setUp() {
        User u1 = userRepository.findByEmailIgnoreCase("u1@test.com")
                .orElseGet(() -> userRepository.save(new User("U1", "u1@test.com", passwordEncoder.encode("pw"), Role.USER)));
        User u2 = userRepository.findByEmailIgnoreCase("u2@test.com")
                .orElseGet(() -> userRepository.save(new User("U2", "u2@test.com", passwordEncoder.encode("pw"), Role.USER)));
        user1Token = "Bearer " + jwtService.generateToken(new CustomUserDetails(u1));
        user2Token = "Bearer " + jwtService.generateToken(new CustomUserDetails(u2));
    }

    @Test
    void enforcesOwnershipAndRejectsInvalidAmounts() throws Exception {
        // Invalid scale rejected with 400
        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "description", "Bad scale",
                                "amount", "100.123",
                                "spentOn", "2026-01-15"
                        ))))
                .andExpect(status().isBadRequest());

        // Create valid expense as user1
        MvcResult created = mockMvc.perform(post("/api/expenses")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "description", "Coffee",
                                "amount", "100.10",
                                "spentOn", "2026-01-15"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(100.10))
                .andReturn();

        JsonNode node = objectMapper.readTree(created.getResponse().getContentAsString());
        long expenseId = node.get("id").asLong();

        // User2 cannot read user1's expense -> 403
        mockMvc.perform(get("/api/expenses/" + expenseId)
                        .header("Authorization", user2Token))
                .andExpect(status().isForbidden());

        // User2 cannot delete user1's expense -> 403
        mockMvc.perform(delete("/api/expenses/" + expenseId)
                        .header("Authorization", user2Token))
                .andExpect(status().isForbidden());

        // Non-existent expense -> 404
        mockMvc.perform(get("/api/expenses/999999")
                        .header("Authorization", user1Token))
                .andExpect(status().isNotFound());
    }
}
