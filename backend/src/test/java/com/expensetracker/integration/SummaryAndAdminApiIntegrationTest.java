package com.expensetracker.integration;

import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;
import com.expensetracker.repository.SummaryJobRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.security.JwtService;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SummaryAndAdminApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private SummaryJobRepository summaryJobRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private ObjectMapper objectMapper;

    private User regularUser;
    private String userToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        regularUser = userRepository.findByEmailIgnoreCase("summaryuser@test.com")
                .orElseGet(() -> userRepository.save(new User("SummaryUser", "summaryuser@test.com", passwordEncoder.encode("pw"), Role.USER)));
        User adminUser = userRepository.findByEmailIgnoreCase("admin@test.com")
                .orElseGet(() -> userRepository.save(new User("Admin", "admin@test.com", passwordEncoder.encode("pw"), Role.ADMIN)));
        userToken = "Bearer " + jwtService.generateToken(new CustomUserDetails(regularUser));
        adminToken = "Bearer " + jwtService.generateToken(new CustomUserDetails(adminUser));
    }

    @Test
    void summaryRequestReturns202Accepted() throws Exception {
        mockMvc.perform(post("/api/summaries")
                        .header("Authorization", userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "periodFrom", "2026-01-01",
                                "periodTo", "2026-01-31",
                                "delivery", "CSV"
                        ))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"));
    }

    @Test
    void regularUserCannotAccessAdminJobsAndAdminCanRetryFailedJob() throws Exception {
        mockMvc.perform(get("/api/admin/jobs")
                        .header("Authorization", userToken))
                .andExpect(status().isForbidden());

        SummaryJob failed = new SummaryJob(regularUser, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), DeliveryMethod.EMAIL);
        failed.setStatus(JobStatus.FAILED);
        failed.setAttemptCount(5);
        failed.setLastError("SMTP connection refused");
        failed.setFinishedAt(Instant.now());
        failed = summaryJobRepository.save(failed);

        mockMvc.perform(post("/api/admin/jobs/" + failed.getId() + "/retry")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.attemptCount").value(0));
    }
}
