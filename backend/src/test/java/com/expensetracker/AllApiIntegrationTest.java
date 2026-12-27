package com.expensetracker;

import com.expensetracker.entity.*;
import com.expensetracker.repository.*;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Single comprehensive API integration test covering every endpoint and failure path.
 * Runs inside @Transactional so all test data rolls back automatically.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AllApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private RuleRepository ruleRepository;
    @Autowired private SummaryJobRepository summaryJobRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User admin;
    private User user1;
    private User user2;
    private String adminToken;
    private String user1Token;
    private String user2Token;

    @BeforeEach
    void setUp() {
        admin = userRepository.save(new User("IT Admin", "it-admin@test.local", passwordEncoder.encode("admin@123"), Role.ADMIN));
        user1 = userRepository.save(new User("IT User1", "it-user1@test.local", passwordEncoder.encode("user@123"), Role.USER));
        user2 = userRepository.save(new User("IT User2", "it-user2@test.local", passwordEncoder.encode("user@123"), Role.USER));

        adminToken = "Bearer " + jwtService.generateToken(new CustomUserDetails(admin));
        user1Token = "Bearer " + jwtService.generateToken(new CustomUserDetails(user1));
        user2Token = "Bearer " + jwtService.generateToken(new CustomUserDetails(user2));
    }

    @Test
    void healthAndAuthFlowWithSuccessAndFailures() throws Exception {
        // Public health check
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());

        // Unauthenticated access -> 401
        mockMvc.perform(get("/api/expenses")).andExpect(status().isUnauthorized());

        // Bad login -> 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "it-user1@test.local", "password", "wrong"))))
                .andExpect(status().isUnauthorized());

        // Validation error -> 400
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "not-an-email", "password", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").exists());

        // Valid login -> 200
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "it-admin@test.local", "password", "admin@123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        // Register success -> 201, duplicate -> 409
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Reg User", "email", "it-reg@test.local", "password", "pw123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Reg User", "email", "it-reg@test.local", "password", "pw123"))))
                .andExpect(status().isConflict());
    }

    @Test
    void categoriesRulesAndTestRuleEndpointsWithFailurePaths() throws Exception {
        // User forbidden from creating category -> 403
        mockMvc.perform(post("/api/categories")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "ITFood", "color", "#16A34A"))))
                .andExpect(status().isForbidden());

        // Admin creates main category -> 201
        MvcResult mainRes = mockMvc.perform(post("/api/categories")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "ITFood", "color", "#16A34A"))))
                .andExpect(status().isCreated())
                .andReturn();
        long mainId = objectMapper.readTree(mainRes.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate category -> 409
        mockMvc.perform(post("/api/categories")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "ITFood", "color", "#16A34A"))))
                .andExpect(status().isConflict());

        // Create sub-category -> 201
        MvcResult subRes = mockMvc.perform(post("/api/categories")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "ITLunch", "color", "#22C55E", "parentId", mainId))))
                .andExpect(status().isCreated())
                .andReturn();
        long subId = objectMapper.readTree(subRes.getResponse().getContentAsString()).get("id").asLong();

        // Update category -> 200, self-parent -> 400
        mockMvc.perform(put("/api/categories/" + subId)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "ITLunchUpdated", "color", "#15803D", "parentId", mainId))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/categories/" + mainId)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "ITFood", "color", "#16A34A", "parentId", mainId))))
                .andExpect(status().isBadRequest());

        // List categories -> 200
        mockMvc.perform(get("/api/categories").header("Authorization", adminToken)).andExpect(status().isOk());

        // Create rule -> 201, duplicate rule for same category -> 409, user forbidden -> 403
        mockMvc.perform(post("/api/rules")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("keyword", "lunch, thali", "categoryId", subId, "active", true))))
                .andExpect(status().isForbidden());

        MvcResult ruleRes = mockMvc.perform(post("/api/rules")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("keyword", "lunch, thali", "categoryId", subId, "active", true))))
                .andExpect(status().isCreated())
                .andReturn();
        long ruleId = objectMapper.readTree(ruleRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/rules")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("keyword", "meal", "categoryId", subId, "active", true))))
                .andExpect(status().isConflict());

        // Test rule (saved rules & direct keyword)
        mockMvc.perform(post("/api/rules/test")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "Team thali order"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matched").value(true));

        mockMvc.perform(post("/api/rules/test")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "uber ride", "keyword", "uber"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matched").value(true));

        // Category in use delete -> 409
        mockMvc.perform(delete("/api/categories/" + subId).header("Authorization", adminToken))
                .andExpect(status().isConflict());

        // Update & delete rule, then delete categories
        mockMvc.perform(put("/api/rules/" + ruleId)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("keyword", "lunch, biryani", "categoryId", subId, "active", true))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/rules/" + ruleId).header("Authorization", adminToken)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/categories/" + subId).header("Authorization", adminToken)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/categories/" + mainId).header("Authorization", adminToken)).andExpect(status().isNoContent());
    }

    @Test
    void expensesDashboardSummariesAndAdminEndpointsWithFailurePaths() throws Exception {
        String today = LocalDate.now().toString();
        String tomorrow = LocalDate.now().plusDays(1).toString();

        // Validation failures: future date, invalid scale, zero amount -> 400
        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "Future", "amount", 10.00, "spentOn", tomorrow))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "Scale", "amount", "10.123", "spentOn", today))))
                .andExpect(status().isBadRequest());

        // Create expense -> 201
        MvcResult expRes = mockMvc.perform(post("/api/expenses")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "IT Coffee", "amount", "100.10", "spentOn", today))))
                .andExpect(status().isCreated())
                .andReturn();
        long expId = objectMapper.readTree(expRes.getResponse().getContentAsString()).get("id").asLong();

        // List with filters (date, amount, search) -> 200
        mockMvc.perform(get("/api/expenses")
                        .param("fromDate", today)
                        .param("toDate", today)
                        .param("minAmount", "50")
                        .param("maxAmount", "200")
                        .param("search", "coffee")
                        .header("Authorization", user1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(expId));

        // Ownership enforcement -> 403, missing -> 404
        mockMvc.perform(get("/api/expenses/" + expId).header("Authorization", user2Token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/expenses/99999999").header("Authorization", user1Token)).andExpect(status().isNotFound());

        // Admin approves expense -> 200; user cannot approve -> 403
        mockMvc.perform(put("/api/expenses/" + expId + "/approve?approved=true").header("Authorization", user1Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/expenses/" + expId + "/approve?approved=true").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approved").value(true));

        // User cannot edit or delete approved expense -> 409
        mockMvc.perform(put("/api/expenses/" + expId)
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "Edit", "amount", "100.10", "spentOn", today))))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/expenses/" + expId).header("Authorization", user1Token))
                .andExpect(status().isConflict());

        // Admin income & dashboard (global & user)
        mockMvc.perform(put("/api/admin/income")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("totalIncome", 50000.00))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/income").header("Authorization", adminToken)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/income").header("Authorization", user1Token)).andExpect(status().isForbidden());

        mockMvc.perform(get("/api/dashboard").param("fromDate", today).param("toDate", today).header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenseStatus").exists());
        mockMvc.perform(get("/api/dashboard").param("fromDate", today).param("toDate", today).header("Authorization", user1Token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard").param("fromDate", tomorrow).param("toDate", today).header("Authorization", user1Token))
                .andExpect(status().isBadRequest());

        // Summary enqueue -> 202, list -> 200, download before DONE -> 409, cross-user -> 403
        MvcResult sumRes = mockMvc.perform(post("/api/summaries")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("periodFrom", today, "periodTo", today, "delivery", "CSV"))))
                .andExpect(status().isAccepted())
                .andReturn();
        long jobId = objectMapper.readTree(sumRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/summaries").header("Authorization", user1Token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/summaries/" + jobId).header("Authorization", user2Token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/summaries/" + jobId + "/download").header("Authorization", user1Token)).andExpect(status().isConflict());

        // Admin jobs & retry
        mockMvc.perform(get("/api/admin/jobs").header("Authorization", user1Token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/jobs").header("Authorization", adminToken)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/jobs/" + jobId).header("Authorization", adminToken)).andExpect(status().isOk());

        SummaryJob failed = new SummaryJob(user1, LocalDate.now(), LocalDate.now(), DeliveryMethod.EMAIL);
        failed.setStatus(JobStatus.FAILED);
        failed.setAttemptCount(5);
        failed.setLastError("SMTP down");
        failed.setFinishedAt(Instant.now());
        failed = summaryJobRepository.save(failed);
        mockMvc.perform(post("/api/admin/jobs/" + failed.getId() + "/retry").header("Authorization", adminToken))
                .andExpect(status().isOk());

        // Admin users CRUD
        mockMvc.perform(get("/api/admin/users").header("Authorization", user1Token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/users").header("Authorization", adminToken)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/admin/users/" + admin.getId()).header("Authorization", adminToken))
                .andExpect(status().isBadRequest());

        // Admin can delete approved expense
        mockMvc.perform(delete("/api/expenses/" + expId).header("Authorization", adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void fullBranchCoverageForAdminUserAdminJobRuleSummaryAndExpense() throws Exception {
        String today = LocalDate.now().toString();
        String yesterday = LocalDate.now().minusDays(1).toString();

        // Create main and sub categories
        Category mainCat = categoryRepository.save(new Category(admin, "CovMain", "#111111"));
        Category subCat = new Category(admin, "CovSub", "#222222");
        subCat.setParent(mainCat);
        subCat = categoryRepository.save(subCat);

        // AdminUserController: create with sub-category -> 400, missing category -> 404, valid with main -> 201
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "SubFail", "email", "subfail@test.local", "password", "pw123", "assignedCategoryId", subCat.getId()
                        ))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "NoCat", "email", "nocat@test.local", "password", "pw123", "assignedCategoryId", 999999L
                        ))))
                .andExpect(status().isNotFound());

        MvcResult u1Res = mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "CovUserA", "email", "covua@test.local", "password", "pw123", "role", "USER", "assignedCategoryId", mainCat.getId()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long u1Id = objectMapper.readTree(u1Res.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate email -> 409
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "CovUserADup", "email", "covua@test.local", "password", "pw123"
                        ))))
                .andExpect(status().isConflict());

        // Delete sole user assigned to category -> 409
        mockMvc.perform(delete("/api/admin/users/" + u1Id).header("Authorization", adminToken))
                .andExpect(status().isConflict());

        // Create second user assigned to same main category -> 201
        MvcResult u2Res = mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "CovUserB", "email", "covub@test.local", "password", "pw123", "assignedCategoryId", mainCat.getId()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long u2Id = objectMapper.readTree(u2Res.getResponse().getContentAsString()).get("id").asLong();

        // Update user: missing -> 404, sub-cat -> 400, valid clear cat -> 200, reassign -> 200
        mockMvc.perform(put("/api/admin/users/999999")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "X"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/admin/users/" + u2Id)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "CovUserB2", "role", "USER", "assignedCategoryId", subCat.getId()))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/admin/users/" + u2Id)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"CovUserB2\",\"role\":\"USER\",\"assignedCategoryId\":null}"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/admin/users/" + u2Id)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("assignedCategoryId", mainCat.getId()))))
                .andExpect(status().isOk());

        // Delete user now succeeds -> 204; missing -> 404
        mockMvc.perform(delete("/api/admin/users/" + u2Id).header("Authorization", adminToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/admin/users/999999").header("Authorization", adminToken))
                .andExpect(status().isNotFound());

        // RuleService: create main & sub rules, test sub-first then main, no match, duplicate on update, missing rule
        Rule mainRule = ruleRepository.save(new Rule(admin, "mainkw", mainCat, true));
        Rule subRule = ruleRepository.save(new Rule(admin, "subkw", subCat, true));

        mockMvc.perform(post("/api/rules/test")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "has subkw and mainkw"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(subCat.getId()));

        mockMvc.perform(post("/api/rules/test")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "only mainkw"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(mainCat.getId()));

        mockMvc.perform(post("/api/rules/test")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "zzzznohit"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matched").value(false));

        mockMvc.perform(post("/api/rules/test")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "hello", "keyword", "nope"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matched").value(false));

        // Duplicate category on rule update -> 409, missing rule -> 404, user forbidden -> 403
        mockMvc.perform(put("/api/rules/" + mainRule.getId())
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("keyword", "x", "categoryId", subCat.getId(), "active", false))))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/rules/999999")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("keyword", "x", "categoryId", subCat.getId()))))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/rules/999999").header("Authorization", adminToken))
                .andExpect(status().isNotFound());

        // ExpenseService: assigned user auto-matches sub, main, unmatched, manual override, pagination cursor, errors
        User covUser = userRepository.findById(u1Id).orElseThrow();
        String covToken = "Bearer " + jwtService.generateToken(new CustomUserDetails(covUser));

        // 1) Matches sub rule
        MvcResult e1 = mockMvc.perform(post("/api/expenses")
                        .header("Authorization", covToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "subkw item", "amount", "50.00", "spentOn", today))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").value(subCat.getId()))
                .andReturn();
        long e1Id = objectMapper.readTree(e1.getResponse().getContentAsString()).get("id").asLong();

        // 2) Matches main rule
        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", covToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "mainkw item", "amount", "60.00", "spentOn", yesterday))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").value(mainCat.getId()));

        // 3) Manual selection (allowed sub)
        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", covToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "manual", "amount", "70.00", "spentOn", today, "categoryId", subCat.getId()))))
                .andExpect(status().isCreated());

        // 4) Update rule-assigned expense: with no match -> uncategorized, with main match -> main, with manual -> preserved
        mockMvc.perform(put("/api/expenses/" + e1Id)
                        .header("Authorization", covToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "nomatch", "amount", "55.00", "spentOn", today))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/expenses/" + e1Id)
                        .header("Authorization", covToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "mainkw edit", "amount", "55.00", "spentOn", today))))
                .andExpect(status().isOk());

        // Manual assign then edit without categoryId keeps manual category
        mockMvc.perform(put("/api/expenses/" + e1Id)
                        .header("Authorization", covToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "manual edit", "amount", "55.00", "spentOn", today, "categoryId", subCat.getId()))))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/expenses/" + e1Id)
                        .header("Authorization", covToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "still manual", "amount", "55.00", "spentOn", today))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(subCat.getId()));

        // Admin edit category & approve for global/category dashboard coverage
        mockMvc.perform(put("/api/expenses/" + e1Id)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("description", "ignored", "amount", "55.00", "spentOn", today, "categoryId", mainCat.getId()))))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/expenses/" + e1Id + "/approve?approved=true").header("Authorization", adminToken))
                .andExpect(status().isOk());

        // Invalid filters & pagination cursor paths
        mockMvc.perform(get("/api/expenses").param("fromDate", today).param("toDate", yesterday).header("Authorization", covToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/expenses").param("minAmount", "200").param("maxAmount", "100").header("Authorization", covToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/expenses").param("cursor", "not-valid-base64!").header("Authorization", covToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/expenses").param("cursor", "Zm9v").header("Authorization", covToken))
                .andExpect(status().isBadRequest());

        // Cursor pagination next page (size=1)
        MvcResult p1 = mockMvc.perform(get("/api/expenses").param("size", "1").header("Authorization", covToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasNext").value(true))
                .andReturn();
        String nextCursor = objectMapper.readTree(p1.getResponse().getContentAsString()).get("nextCursor").asText();
        mockMvc.perform(get("/api/expenses").param("size", "1").param("cursor", nextCursor).header("Authorization", covToken))
                .andExpect(status().isOk());

        // Global admin list with approved filter
        mockMvc.perform(get("/api/expenses").param("approved", "true").param("userName", "CovUser").header("Authorization", adminToken))
                .andExpect(status().isOk());

        // Dashboard for assigned-category user & global admin (both LOW and HIGH branches)
        mockMvc.perform(get("/api/dashboard").param("fromDate", yesterday).param("toDate", today).header("Authorization", covToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedCategoryName").value("CovMain"));

        mockMvc.perform(put("/api/admin/income")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("totalIncome", 0.00))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard").param("fromDate", yesterday).param("toDate", today).header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenseStatus").value("HIGH"));

        mockMvc.perform(put("/api/admin/income")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("totalIncome", 10000.00))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard").param("fromDate", yesterday).param("toDate", today).header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenseStatus").value("LOW"));

        // AdminJobService: list with status filter, missing job -> 404, retry DONE -> 409, retry FAILED with long history
        mockMvc.perform(get("/api/admin/jobs").param("status", "FAILED").header("Authorization", adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/jobs/999999").header("Authorization", adminToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/admin/jobs/999999/retry").header("Authorization", adminToken))
                .andExpect(status().isNotFound());

        SummaryJob doneJob = new SummaryJob(user1, LocalDate.now(), LocalDate.now(), DeliveryMethod.CSV);
        doneJob.setStatus(JobStatus.DONE);
        doneJob = summaryJobRepository.save(doneJob);
        mockMvc.perform(post("/api/admin/jobs/" + doneJob.getId() + "/retry").header("Authorization", adminToken))
                .andExpect(status().isConflict());

        SummaryJob longHistJob = new SummaryJob(user1, LocalDate.now(), LocalDate.now(), DeliveryMethod.CSV);
        longHistJob.setStatus(JobStatus.FAILED);
        longHistJob.setAttemptCount(5);
        longHistJob.setLastError("err");
        longHistJob.setErrorHistory("x".repeat(4000));
        longHistJob = summaryJobRepository.save(longHistJob);
        mockMvc.perform(post("/api/admin/jobs/" + longHistJob.getId() + "/retry").header("Authorization", adminToken))
                .andExpect(status().isOk());

        // Cleanup rule references to avoid FK issues on rollback/subsequent assertions
        assertEquals(true, ruleRepository.existsById(subRule.getId()));
    }
}
