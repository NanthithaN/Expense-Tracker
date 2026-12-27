
package com.expensetracker.service;

import com.expensetracker.dto.RuleDtos.RuleRequest;
import com.expensetracker.dto.RuleDtos.RuleResponse;
import com.expensetracker.dto.RuleDtos.RuleTestRequest;
import com.expensetracker.dto.RuleDtos.RuleTestResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Rule;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ForbiddenAccessException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.RuleRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.strategy.CategorizationResult;
import com.expensetracker.strategy.CategorizationStrategy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.Answer;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RuleServiceTest {

    @Mock
    private RuleRepository ruleRepository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CategorizationStrategy categorizationStrategy;

    @InjectMocks
    private RuleService ruleService;

    private User owner;
    private Category category;

    private final Long ownerId = 1L;
    private final Long ruleId = 10L;
    private final Long categoryId = 5L;

    @BeforeEach
    void setUp() {
        owner = mockUser(ownerId);
        category = mockCategory(categoryId, "Food", null);
    }

    // =========================================================
    // LIST
    // =========================================================

    @Test
    void listReturnsRulesSuccessfullyTest() {

        Rule rule = mockRule(
                ruleId, ownerId, "food", category, true
        );

        when(ruleRepository.findByOwnerIdWithCategory(ownerId))
                .thenReturn(List.of(rule));

        List<RuleResponse> response = ruleService.list(ownerId);

        assertEquals(1, response.size());
        assertEquals(ruleId, response.get(0).id());
        assertEquals(ownerId, response.get(0).ownerId());
        assertEquals("food", response.get(0).keyword());
        assertEquals(categoryId, response.get(0).categoryId());
        assertEquals("Food", response.get(0).categoryName());
        assertTrue(response.get(0).active());
    }

    @Test
    void listReturnsEmptyListTest() {

        when(ruleRepository.findByOwnerIdWithCategory(ownerId))
                .thenReturn(List.of());

        List<RuleResponse> response = ruleService.list(ownerId);

        assertNotNull(response);
        assertTrue(response.isEmpty());

        verify(ruleRepository).findByOwnerIdWithCategory(ownerId);
    }

    // =========================================================
    // CREATE
    // =========================================================

    @Test
    void createRuleSuccessfullyTest() {

        when(categoryService.getOwnedCategory(ownerId, categoryId))
                .thenReturn(category);

        when(ruleRepository.existsByCategoryId(categoryId))
                .thenReturn(false);

        when(userRepository.getReferenceById(ownerId))
                .thenReturn(owner);

        when(ruleRepository.save(any(Rule.class)))
                .thenAnswer(invocation ->
                        mockRule(
                                ruleId,
                                ownerId,
                                "food",
                                category,
                                true
                        )
                );

        RuleRequest request =
                new RuleRequest("  food  ", categoryId, true);

        RuleResponse response =
                ruleService.create(ownerId, request);

        ArgumentCaptor<Rule> captor =
                ArgumentCaptor.forClass(Rule.class);

        verify(ruleRepository).save(captor.capture());

        Rule savedRule = captor.getValue();

        assertEquals("food", savedRule.getKeyword());
        assertEquals(category, savedRule.getCategory());
        assertEquals(owner, savedRule.getOwner());
        assertTrue(savedRule.isActive());

        assertEquals(ruleId, response.id());
        assertEquals("food", response.keyword());
        assertEquals(categoryId, response.categoryId());
        assertTrue(response.active());
    }

    @Test
    void createRuleDefaultsActiveToTrueWhenNullTest() {

        when(categoryService.getOwnedCategory(ownerId, categoryId))
                .thenReturn(category);

        when(ruleRepository.existsByCategoryId(categoryId))
                .thenReturn(false);

        when(userRepository.getReferenceById(ownerId))
                .thenReturn(owner);

        when(ruleRepository.save(any(Rule.class)))
                .thenAnswer(invocation ->
                        mockRule(
                                ruleId,
                                ownerId,
                                "food",
                                category,
                                true
                        )
                );

        RuleRequest request =
                new RuleRequest("food", categoryId, null);

        RuleResponse response =
                ruleService.create(ownerId, request);

        ArgumentCaptor<Rule> captor =
                ArgumentCaptor.forClass(Rule.class);

        verify(ruleRepository).save(captor.capture());

        assertTrue(captor.getValue().isActive());
        assertTrue(response.active());
    }

    @Test
    void createRuleWithInactiveStatusTest() {

        when(categoryService.getOwnedCategory(ownerId, categoryId))
                .thenReturn(category);

        when(ruleRepository.existsByCategoryId(categoryId))
                .thenReturn(false);

        when(userRepository.getReferenceById(ownerId))
                .thenReturn(owner);

        when(ruleRepository.save(any(Rule.class)))
                .thenAnswer(invocation ->
                        mockRule(
                                ruleId,
                                ownerId,
                                "food",
                                category,
                                false
                        )
                );

        RuleRequest request =
                new RuleRequest("food", categoryId, false);

        RuleResponse response =
                ruleService.create(ownerId, request);

        assertFalse(response.active());
    }

    @Test
    void createRejectsDuplicateCategoryRuleTest() {

        when(categoryService.getOwnedCategory(ownerId, categoryId))
                .thenReturn(category);

        when(ruleRepository.existsByCategoryId(categoryId))
                .thenReturn(true);

        RuleRequest request =
                new RuleRequest("food", categoryId, true);

        assertThrows(
                ConflictException.class,
                () -> ruleService.create(ownerId, request)
        );

        verify(userRepository, never()).getReferenceById(any());
        verify(ruleRepository, never()).save(any());
    }

    // =========================================================
    // UPDATE
    // =========================================================

    @Test
    void updateRuleSuccessfullyTest() {

        Rule rule = new Rule(
                owner,
                "old",
                category,
                true
        );

        when(ruleRepository.findByIdWithCategory(ruleId))
                .thenReturn(Optional.of(rule));

        when(categoryService.getOwnedCategory(ownerId, categoryId))
                .thenReturn(category);

        when(ruleRepository.existsByCategoryIdAndIdNot(
                categoryId, ruleId))
                .thenReturn(false);

        when(ruleRepository.save(rule))
                .thenReturn(rule);

        RuleRequest request =
                new RuleRequest("  updated  ", categoryId, false);

        RuleResponse response =
                ruleService.update(ownerId, ruleId, request);

        verify(ruleRepository).save(rule);

        assertEquals("updated", rule.getKeyword());
        assertEquals(category, rule.getCategory());
        assertFalse(rule.isActive());

        assertEquals("updated", response.keyword());
        assertFalse(response.active());
    }

    @Test
    void updateRuleKeepsExistingActiveStatusWhenRequestActiveIsNullTest() {

        Rule rule = new Rule(
                owner,
                "old",
                category,
                true
        );

        when(ruleRepository.findByIdWithCategory(ruleId))
                .thenReturn(Optional.of(rule));

        when(categoryService.getOwnedCategory(ownerId, categoryId))
                .thenReturn(category);

        when(ruleRepository.existsByCategoryIdAndIdNot(
                categoryId, ruleId))
                .thenReturn(false);

        when(ruleRepository.save(rule))
                .thenReturn(rule);

        RuleRequest request =
                new RuleRequest("updated", categoryId, null);

        RuleResponse response =
                ruleService.update(ownerId, ruleId, request);

        assertEquals("updated", rule.getKeyword());
        assertTrue(rule.isActive());
        assertTrue(response.active());

        verify(ruleRepository).save(rule);
    }

    @Test
    void updateRejectsDuplicateCategoryRuleTest() {

        Rule rule = mockRule(
                ruleId, ownerId, "old", category, true
        );

        when(ruleRepository.findByIdWithCategory(ruleId))
                .thenReturn(Optional.of(rule));

        when(categoryService.getOwnedCategory(ownerId, categoryId))
                .thenReturn(category);

        when(ruleRepository.existsByCategoryIdAndIdNot(
                categoryId, ruleId))
                .thenReturn(true);

        RuleRequest request =
                new RuleRequest("updated", categoryId, true);

        assertThrows(
                ConflictException.class,
                () -> ruleService.update(ownerId, ruleId, request)
        );

        verify(ruleRepository, never()).save(any());
    }

    @Test
    void updateThrowsWhenRuleDoesNotExistTest() {

        when(ruleRepository.findByIdWithCategory(ruleId))
                .thenReturn(Optional.empty());

        RuleRequest request =
                new RuleRequest("updated", categoryId, true);

        assertThrows(
                ResourceNotFoundException.class,
                () -> ruleService.update(ownerId, ruleId, request)
        );

        verifyNoInteractions(categoryService);
        verify(ruleRepository, never()).save(any());
    }

    @Test
    void updateRejectsRuleOwnedByAnotherUserTest() {

        Rule rule = mockRule(
                ruleId, 99L, "old", category, true
        );

        when(ruleRepository.findByIdWithCategory(ruleId))
                .thenReturn(Optional.of(rule));

        RuleRequest request =
                new RuleRequest("updated", categoryId, true);

        assertThrows(
                ForbiddenAccessException.class,
                () -> ruleService.update(ownerId, ruleId, request)
        );

        verifyNoInteractions(categoryService);
        verify(ruleRepository, never()).save(any());
    }

    // =========================================================
    // DELETE
    // =========================================================

    @Test
    void deleteRuleSuccessfullyTest() {

        Rule rule = mockRule(
                ruleId, ownerId, "food", category, true
        );

        when(ruleRepository.findByIdWithCategory(ruleId))
                .thenReturn(Optional.of(rule));

        ruleService.delete(ownerId, ruleId);

        verify(ruleRepository).delete(rule);
    }

    @Test
    void deleteThrowsWhenRuleDoesNotExistTest() {

        when(ruleRepository.findByIdWithCategory(ruleId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> ruleService.delete(ownerId, ruleId)
        );

        verify(ruleRepository, never()).delete(any());
    }

    @Test
    void deleteRejectsRuleOwnedByAnotherUserTest() {

        Rule rule = mockRule(
                ruleId, 99L, "food", category, true
        );

        when(ruleRepository.findByIdWithCategory(ruleId))
                .thenReturn(Optional.of(rule));

        assertThrows(
                ForbiddenAccessException.class,
                () -> ruleService.delete(ownerId, ruleId)
        );

        verify(ruleRepository, never()).delete(any());
    }

    // =========================================================
    // TEST RULE - DIRECT KEYWORD
    // =========================================================

    @Test
    void testRuleMatchesKeywordIgnoringCaseTest() {

        RuleTestRequest request =
                new RuleTestRequest(
                        "Bought FOOD items",
                        "food"
                );

        RuleTestResponse response =
                ruleService.testRule(ownerId, request);

        assertTrue(response.matched());
        assertEquals("food", response.matchedKeyword());

        verifyNoInteractions(ruleRepository);
        verifyNoInteractions(categorizationStrategy);
    }

    @Test
    void testRuleDoesNotMatchKeywordTest() {

        RuleTestRequest request =
                new RuleTestRequest(
                        "Bought travel items",
                        "food"
                );

        RuleTestResponse response =
                ruleService.testRule(ownerId, request);

        assertFalse(response.matched());
        assertNull(response.matchedKeyword());

        verifyNoInteractions(ruleRepository);
        verifyNoInteractions(categorizationStrategy);
    }

    @Test
    void testRuleTrimsKeywordBeforeMatchingTest() {

        RuleTestRequest request =
                new RuleTestRequest(
                        "Bought FOOD items",
                        "  food  "
                );

        RuleTestResponse response =
                ruleService.testRule(ownerId, request);

        assertTrue(response.matched());
        assertEquals("food", response.matchedKeyword());
    }

    @Test
    void testRuleUsesRootLocaleForCaseConversionTest() {

        RuleTestRequest request =
                new RuleTestRequest(
                        "FOOD purchase",
                        "food"
                );

        RuleTestResponse response =
                ruleService.testRule(ownerId, request);

        assertTrue(response.matched());
    }

    // =========================================================
    // TEST RULE - AUTOMATIC CATEGORIZATION
    // =========================================================

    @Test
    void testRuleReturnsNoMatchWhenNoRulesMatchTest() {

        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of());

        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(CategorizationResult.noMatch());

        RuleTestRequest request =
                new RuleTestRequest("Unknown purchase", null);

        RuleTestResponse response =
                ruleService.testRule(ownerId, request);

        assertFalse(response.matched());
        assertNull(response.ruleId());
        assertNull(response.matchedKeyword());
        assertNull(response.categoryId());
        assertNull(response.categoryName());

        verify(categorizationStrategy, times(2))
                .match(eq("Unknown purchase"), anyList());
    }

    @Test
    void testRuleMatchesSubCategoryFirstTest() {

        Category mainCategory =
                mockCategory(100L, "Food", null);

        Category subCategory =
                mockCategory(101L, "Lunch", mainCategory);

        Rule rule = mockRule(
                20L, ownerId, "lunch", subCategory, true
        );

        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of(rule));

        // Build the result before stubbing the strategy.
        CategorizationResult matchedResult =
                CategorizationResult.matched(rule);

        when(categorizationStrategy.match(
                eq("Lunch purchase"), anyList()))
                .thenReturn(matchedResult);

        RuleTestRequest request =
                new RuleTestRequest("Lunch purchase", null);

        RuleTestResponse response =
                ruleService.testRule(ownerId, request);

        assertTrue(response.matched());
        assertEquals(20L, response.ruleId());
        assertEquals("lunch", response.matchedKeyword());
        assertEquals(101L, response.categoryId());
        assertEquals("Lunch", response.categoryName());

        verify(categorizationStrategy, times(1))
                .match(eq("Lunch purchase"), anyList());
    }

    @Test
    void testRuleFallsBackToMainCategoryTest() {

        Category mainCategory =
                mockCategory(100L, "Food", null);

        Category subCategory =
                mockCategory(101L, "Lunch", mainCategory);

        Rule subRule = mockRule(
                20L, ownerId, "lunch", subCategory, true
        );

        Rule mainRule = mockRule(
                21L, ownerId, "food", mainCategory, true
        );

        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of(subRule, mainRule));

        CategorizationResult noMatch =
                CategorizationResult.noMatch();

        CategorizationResult mainMatch =
                CategorizationResult.matched(mainRule);

        when(categorizationStrategy.match(
                eq("Food purchase"), anyList()))
                .thenReturn(noMatch, mainMatch);

        RuleTestRequest request =
                new RuleTestRequest("Food purchase", null);

        RuleTestResponse response =
                ruleService.testRule(ownerId, request);

        assertTrue(response.matched());
        assertEquals(21L, response.ruleId());
        assertEquals("food", response.matchedKeyword());
        assertEquals(100L, response.categoryId());
        assertEquals("Food", response.categoryName());

        verify(categorizationStrategy, times(2))
                .match(eq("Food purchase"), anyList());
    }

    @Test
    void testRulePassesOnlySubCategoryRulesFirstTest() {

        Category mainCategory =
                mockCategory(100L, "Food", null);

        Category subCategory =
                mockCategory(101L, "Lunch", mainCategory);

        Rule subRule = mockRule(
                20L, ownerId, "lunch", subCategory, true
        );

        Rule mainRule = mockRule(
                21L, ownerId, "food", mainCategory, true
        );

        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of(subRule, mainRule));

        when(categorizationStrategy.match(
                eq("Lunch purchase"), anyList()))
                .thenReturn(CategorizationResult.noMatch());

        RuleTestRequest request =
                new RuleTestRequest("Lunch purchase", null);

        ruleService.testRule(ownerId, request);

        ArgumentCaptor<List<Rule>> captor =
                ArgumentCaptor.forClass(List.class);

        // First call: subcategory rules.
        // Second call: fallback to main-category rules.
        verify(categorizationStrategy, times(2)).match(
                eq("Lunch purchase"),
                captor.capture()
        );

        List<Rule> subCategoryRules = captor.getAllValues().get(0);
        List<Rule> mainCategoryRules = captor.getAllValues().get(1);

        assertEquals(1, subCategoryRules.size());
        assertTrue(subCategoryRules.contains(subRule));
        assertFalse(subCategoryRules.contains(mainRule));

        assertEquals(1, mainCategoryRules.size());
        assertTrue(mainCategoryRules.contains(mainRule));
        assertFalse(mainCategoryRules.contains(subRule));
    }

    @Test
    void testRulePassesOnlyMainCategoryRulesOnFallbackTest() {

        Category mainCategory =
                mockCategory(100L, "Food", null);

        Category subCategory =
                mockCategory(101L, "Lunch", mainCategory);

        Rule subRule = mockRule(
                20L, ownerId, "lunch", subCategory, true
        );

        Rule mainRule = mockRule(
                21L, ownerId, "food", mainCategory, true
        );

        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of(subRule, mainRule));

        when(categorizationStrategy.match(
                eq("Unknown purchase"), anyList()))
                .thenReturn(CategorizationResult.noMatch());

        RuleTestRequest request =
                new RuleTestRequest("Unknown purchase", null);

        ruleService.testRule(ownerId, request);

        ArgumentCaptor<List<Rule>> captor =
                ArgumentCaptor.forClass(List.class);

        verify(categorizationStrategy, times(2)).match(
                eq("Unknown purchase"),
                captor.capture()
        );

        List<Rule> firstCallRules = captor.getAllValues().get(0);
        List<Rule> fallbackRules = captor.getAllValues().get(1);

        assertEquals(1, firstCallRules.size());
        assertTrue(firstCallRules.contains(subRule));

        assertEquals(1, fallbackRules.size());
        assertTrue(fallbackRules.contains(mainRule));
        assertFalse(fallbackRules.contains(subRule));
    }

    // =========================================================
    // HELPERS
    // =========================================================

    private User mockUser(Long id) {

        return mock(User.class, invocation -> {
            if (invocation.getMethod().getName().equals("getId")) {
                return id;
            }

            return org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation);
        });
    }

    private Category mockCategory(
            Long id,
            String name,
            Category parent
    ) {

        return mock(Category.class, invocation -> {
            switch (invocation.getMethod().getName()) {
                case "getId":
                    return id;
                case "getName":
                    return name;
                case "getParent":
                    return parent;
                default:
                    return org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation);
            }
        });
    }

    private Rule mockRule(
            Long id,
            Long ruleOwnerId,
            String keyword,
            Category ruleCategory,
            boolean active
    ) {

        User ruleOwner = mockUser(ruleOwnerId);

        return mock(Rule.class, invocation -> {
            switch (invocation.getMethod().getName()) {
                case "getId":
                    return id;
                case "getOwner":
                    return ruleOwner;
                case "getKeyword":
                    return keyword;
                case "getCategory":
                    return ruleCategory;
                case "isActive":
                    return active;
                default:
                    return org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation);
            }
        });
    }
}
