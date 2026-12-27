package com.expensetracker.repository;

import com.expensetracker.entity.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Repository tests running against PostgreSQL.
 * Each test runs in a transaction that is automatically rolled back after the test,
 * so tables remain intact while zero test data lingers in the database.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Transactional
class RepositoriesTest {

    @Autowired private UserRepository userRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private RuleRepository ruleRepository;
    @Autowired private ExpenseRepository expenseRepository;
    @Autowired private SummaryJobRepository summaryJobRepository;
    @Autowired private FinancialSettingRepository settingRepository;

    private User testUser;
    private Category mainCat;
    private Category subCat;

    @BeforeAll
    static void beforeAll() {
        // Test suite initialization hook
    }

    @AfterAll
    static void afterAll() {
        // Test suite cleanup hook
    }

    @BeforeEach
    void setUp() {
        testUser = userRepository.save(new User("RepoTest", "repotest@example.com", "hash", Role.USER));
        mainCat = categoryRepository.save(new Category(testUser, "RepoFood", "#16A34A"));
        subCat = new Category(testUser, "RepoLunch", "#22C55E");
        subCat.setParent(mainCat);
        subCat = categoryRepository.save(subCat);
    }

    @AfterEach
    void tearDown() {
        // @Transactional rolls back all test inserts automatically on PostgreSQL
    }

    @Test
    void userCategoryRuleExpenseJobAndSettingRepositoriesWork() {
        assertTrue(userRepository.existsByEmailIgnoreCase("repotest@example.com"));
        assertEquals(1, categoryRepository.findByParentIdOrderByNameAsc(mainCat.getId()).size());

        Rule rule = ruleRepository.save(new Rule(testUser, "lunch", subCat, true));
        assertTrue(ruleRepository.existsByCategoryId(subCat.getId()));
        assertFalse(ruleRepository.findAllActiveWithCategory().isEmpty());

        Expense exp = expenseRepository.save(new Expense(
                testUser, "Team lunch", new BigDecimal("250.00"), LocalDate.now(), subCat, CategorySource.RULE, rule
        ));
        exp.setApproved(true);
        expenseRepository.save(exp);

        var page = expenseRepository.findCursorPage(
                testUser.getId(), null, null, mainCat.getId(), null, null, "lunch", null, null, PageRequest.of(0, 10)
        );
        assertFalse(page.isEmpty());

        SummaryJob job = summaryJobRepository.save(
                new SummaryJob(testUser, LocalDate.now(), LocalDate.now(), DeliveryMethod.CSV)
        );
        assertTrue(summaryJobRepository.findByIdWithOwner(job.getId()).isPresent());

        settingRepository.save(new FinancialSetting("TEST_KEY", new BigDecimal("100.00")));
        assertTrue(settingRepository.findById("TEST_KEY").isPresent());
    }

    @Test
    @Disabled("Example disabled test placeholder - enable when testing schema constraints manually")
    void disabledConstraintCheck() {
        fail("Should remain disabled");
    }
}
