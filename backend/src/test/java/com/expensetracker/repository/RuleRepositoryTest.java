
package com.expensetracker.repository;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.Rule;
import com.expensetracker.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class RuleRepositoryTest {

    @Autowired
    private RuleRepository ruleRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private User owner;
    private User anotherOwner;

    private Category food;
    private Category travel;

    @BeforeEach
    void setUp() {

        owner = new User(
                "Test User",
                "test@example.com",
                "password",
                Role.USER
        );

        anotherOwner = new User(
                "Another User",
                "another@example.com",
                "password",
                Role.USER
        );

        entityManager.persist(owner);
        entityManager.persist(anotherOwner);

        food = new Category(owner, "Food", "#FF0000");
        travel = new Category(owner, "Travel", "#00FF00");

        entityManager.persist(food);
        entityManager.persist(travel);

        entityManager.flush();
        entityManager.clear();
    }

    // --------------------------------------------------
    // FIND BY OWNER ID WITH CATEGORY
    // --------------------------------------------------

    @Test
    void findByOwnerIdWithCategoryReturnsOwnersRulesTest() {

        createRule(owner, "restaurant", food, true);
        createRule(owner, "bus", travel, true);
        createRule(anotherOwner, "hotel", food, true);

        List<Rule> result =
                ruleRepository.findByOwnerIdWithCategory(owner.getId());

        assertEquals(2, result.size());

        assertTrue(result.stream().allMatch(
                rule -> rule.getOwner().getId().equals(owner.getId())
        ));

        assertEquals("Food", result.get(0).getCategory().getName());
        assertEquals("Travel", result.get(1).getCategory().getName());
    }

    @Test
    void findByOwnerIdWithCategoryReturnsEmptyWhenNoRulesExistTest() {

        List<Rule> result =
                ruleRepository.findByOwnerIdWithCategory(owner.getId());

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // FIND ACTIVE RULES BY OWNER
    // --------------------------------------------------

    @Test
    void findActiveByOwnerIdWithCategoryReturnsOnlyActiveRulesTest() {

        createRule(owner, "restaurant", food, true);
        createRule(owner, "hotel", travel, false);
        createRule(anotherOwner, "cafe", food, true);

        List<Rule> result =
                ruleRepository.findActiveByOwnerIdWithCategory(owner.getId());

        assertEquals(1, result.size());
        assertEquals("restaurant", result.get(0).getKeyword());
        assertTrue(result.get(0).isActive());
        assertEquals("Food", result.get(0).getCategory().getName());
    }

    @Test
    void findActiveByOwnerIdWithCategoryReturnsEmptyWhenNoActiveRulesTest() {

        createRule(owner, "restaurant", food, false);

        List<Rule> result =
                ruleRepository.findActiveByOwnerIdWithCategory(owner.getId());

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // FIND ALL ACTIVE RULES
    // --------------------------------------------------

    @Test
    void findAllActiveWithCategoryReturnsActiveRulesFromAllOwnersTest() {

        createRule(owner, "restaurant", food, true);
        createRule(anotherOwner, "hotel", travel, true);
        createRule(owner, "bus", travel, false);

        List<Rule> result =
                ruleRepository.findAllActiveWithCategory();

        assertEquals(2, result.size());

        assertTrue(result.stream().allMatch(Rule::isActive));
    }

    @Test
    void findAllActiveWithCategoryReturnsEmptyWhenNoActiveRulesTest() {

        createRule(owner, "restaurant", food, false);

        List<Rule> result =
                ruleRepository.findAllActiveWithCategory();

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // FIND BY ID WITH CATEGORY
    // --------------------------------------------------

    @Test
    void findByIdWithCategoryReturnsRuleTest() {

        Rule rule = createRule(owner, "restaurant", food, true);

        Optional<Rule> result =
                ruleRepository.findByIdWithCategory(rule.getId());

        assertTrue(result.isPresent());
        assertEquals("restaurant", result.get().getKeyword());
        assertEquals("Food", result.get().getCategory().getName());
    }

    @Test
    void findByIdWithCategoryReturnsEmptyWhenNotFoundTest() {

        Optional<Rule> result =
                ruleRepository.findByIdWithCategory(99999L);

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // EXISTS BY CATEGORY ID
    // --------------------------------------------------

    @Test
    void existsByCategoryIdReturnsTrueWhenRuleExistsTest() {

        createRule(owner, "restaurant", food, true);

        assertTrue(ruleRepository.existsByCategoryId(food.getId()));
    }

    @Test
    void existsByCategoryIdReturnsFalseWhenRuleDoesNotExistTest() {

        assertFalse(ruleRepository.existsByCategoryId(travel.getId()));
    }

    // --------------------------------------------------
    // EXISTS BY CATEGORY ID AND ID NOT
    // --------------------------------------------------

    @Test
    void existsByCategoryIdAndIdNotReturnsTrueForAnotherRuleTest() {

        Rule first = createRule(owner, "restaurant", food, true);
        createRule(owner, "cafe", food, true);

        assertTrue(
                ruleRepository.existsByCategoryIdAndIdNot(
                        food.getId(),
                        first.getId()
                )
        );
    }

    @Test
    void existsByCategoryIdAndIdNotReturnsFalseWhenOnlySameRuleExistsTest() {

        Rule rule = createRule(owner, "restaurant", food, true);

        assertFalse(
                ruleRepository.existsByCategoryIdAndIdNot(
                        food.getId(),
                        rule.getId()
                )
        );
    }

    @Test
    void existsByCategoryIdAndIdNotReturnsFalseWhenCategoryHasNoRulesTest() {

        assertFalse(
                ruleRepository.existsByCategoryIdAndIdNot(
                        travel.getId(),
                        99999L
                )
        );
    }

    // --------------------------------------------------
    // HELPER
    // --------------------------------------------------

    private Rule createRule(
            User ruleOwner,
            String keyword,
            Category category,
            boolean active
    ) {

        Rule rule = new Rule(
                ruleOwner,
                keyword,
                category,
                active
        );

        entityManager.persist(rule);
        entityManager.flush();

        return rule;
    }
}
