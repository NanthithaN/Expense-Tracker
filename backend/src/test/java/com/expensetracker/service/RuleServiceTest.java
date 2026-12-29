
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
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of());
        when(categorizationStrategy.match(anyString(), anyList())).thenReturn(CategorizationResult.noMatch());

        RuleTestRequest request =
                new RuleTestRequest(
                        "Bought FOOD items",
                        "food"
                );

        RuleTestResponse response =
                ruleService.testRule(ownerId, request);

        assertTrue(response.matched());
        assertEquals("food", response.matchedKeyword());
    }

    @Test
    void testRuleDoesNotMatchKeywordTest() {
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of());
        when(categorizationStrategy.match(anyString(), anyList())).thenReturn(CategorizationResult.noMatch());

        RuleTestRequest request =
                new RuleTestRequest(
                        "Bought travel items",
                        "food"
                );

        RuleTestResponse response =
                ruleService.testRule(ownerId, request);

        assertFalse(response.matched());
        assertNull(response.matchedKeyword());
    }

    @Test
    void testRuleTrimsKeywordBeforeMatchingTest() {
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of());
        when(categorizationStrategy.match(anyString(), anyList())).thenReturn(CategorizationResult.noMatch());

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
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of());
        when(categorizationStrategy.match(anyString(), anyList())).thenReturn(CategorizationResult.noMatch());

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
        assertEquals("Lunch, Food", response.categoryName());

        verify(categorizationStrategy, times(2))
                .match(eq("Lunch purchase"), anyList());
    }

    @Test
    void testRuleCoversOptionalKeywordFilteringAndHelpersTest() {
        Category mainCat = mockCategory(100L, "Food", null);
        Category subCat = mockCategory(101L, "Lunch", mainCat);
        Category travelCat = mockCategory(102L, "Travel", null);

        Rule subRule = mockRule(20L, ownerId, " , lunch, dinner", subCat, true);
        Rule mainRule = mockRule(21L, ownerId, "food, meal", mainCat, true);
        Rule travelRule = mockRule(22L, ownerId, "uber", travelCat, true);
        Rule nullKwRule = mockRule(23L, ownerId, null, mainCat, true);

        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of(subRule, mainRule, travelRule, nullKwRule));

        // 1) Optional keyword matches parent category, sub-category, and rule keyword; skips Travel
        CategorizationResult subMatched = CategorizationResult.matched(subRule);
        CategorizationResult mainMatched = CategorizationResult.matched(mainRule);
        CategorizationResult nullKwMatched = CategorizationResult.matched(nullKwRule);

        Rule duplicateSubRule = mockRule(24L, ownerId, "LUNCH, Food", subCat, true);
        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of(subRule, mainRule, travelRule, nullKwRule));

        ArgumentCaptor<List<Rule>> subListCaptor = ArgumentCaptor.forClass(List.class);
        when(categorizationStrategy.match(eq("lunch meal"), anyList()))
                .thenReturn(subMatched)
                .thenReturn(mainMatched);

        RuleTestResponse optRes = ruleService.testRule(ownerId, new RuleTestRequest("lunch meal", "food, , lunch"));
        assertTrue(optRes.matched());
        assertEquals(20L, optRes.ruleId());
        assertEquals(101L, optRes.categoryId());
        assertEquals("lunch, meal", optRes.matchedKeyword());
        assertEquals("Lunch, Food", optRes.categoryName());

        verify(categorizationStrategy, times(2)).match(eq("lunch meal"), subListCaptor.capture());
        List<Rule> capturedSubRules = subListCaptor.getAllValues().get(0);
        List<Rule> capturedMainRules = subListCaptor.getAllValues().get(1);
        assertTrue(capturedSubRules.contains(subRule));
        assertFalse(capturedSubRules.contains(travelRule));
        assertFalse(capturedSubRules.contains(mainRule));
        assertTrue(capturedMainRules.contains(mainRule));
        assertFalse(capturedMainRules.contains(travelRule));
        assertFalse(capturedMainRules.contains(subRule));

        // 2) Match main rule only with ruleId == null branch and null rule keywords fallback
        when(categorizationStrategy.match(eq("anything"), anyList()))
                .thenReturn(CategorizationResult.noMatch())
                .thenReturn(nullKwMatched);

        RuleTestResponse mainOnlyRes = ruleService.testRule(ownerId, new RuleTestRequest("anything", " "));
        assertTrue(mainOnlyRes.matched());
        assertEquals(23L, mainOnlyRes.ruleId());
        assertEquals(100L, mainOnlyRes.categoryId());
        assertEquals("", mainOnlyRes.matchedKeyword());
        assertEquals("Food", mainOnlyRes.categoryName());

        // 3) No keyword word in description falls back to ruleKeywords.trim()
        when(categorizationStrategy.match(eq("xyz"), anyList()))
                .thenReturn(CategorizationResult.noMatch())
                .thenReturn(mainMatched);
        RuleTestResponse fallbackWordRes = ruleService.testRule(ownerId, new RuleTestRequest("xyz", null));
        assertTrue(fallbackWordRes.matched());
        assertEquals(21L, fallbackWordRes.ruleId());
        assertEquals("food, meal", fallbackWordRes.matchedKeyword());
        assertEquals("Food", fallbackWordRes.categoryName());

        // 4) Sub-rule matched with duplicate keyword and parent == null branch
        Rule parentlessSub = mockRule(25L, ownerId, "LUNCH, extra", mainCat, true);
        CategorizationResult dupMatched = CategorizationResult.matched(duplicateSubRule);
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of(duplicateSubRule, parentlessSub));
        when(categorizationStrategy.match(eq("lunch"), anyList()))
                .thenReturn(dupMatched)
                .thenReturn(CategorizationResult.noMatch());
        RuleTestResponse dupRes = ruleService.testRule(ownerId, new RuleTestRequest("lunch", "lunch"));
        assertTrue(dupRes.matched());
        assertEquals("lunch", dupRes.matchedKeyword());
        assertEquals("Lunch, Food", dupRes.categoryName());

        // 5) Optional keyword with only blank entries / non-matching keyword excludes unrelated rules
        when(categorizationStrategy.match(eq("uber"), anyList()))
                .thenReturn(CategorizationResult.noMatch());
        RuleTestResponse noMatchOpt = ruleService.testRule(ownerId, new RuleTestRequest("uber", "nonexistent"));
        assertFalse(noMatchOpt.matched());
        assertNull(noMatchOpt.ruleId());
        assertNull(noMatchOpt.matchedKeyword());
        assertNull(noMatchOpt.categoryId());
        assertNull(noMatchOpt.categoryName());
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
                case "isActive":
                    return true;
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

    @Test
    void createUpdateDeleteAndListCoverInactiveCategoryBranchesTest() {
        Category inactiveCat = mock(Category.class, inv -> switch (inv.getMethod().getName()) {
            case "getId" -> 99L;
            case "getName" -> "Old";
            case "getParent" -> null;
            case "isActive" -> false;
            default -> org.mockito.Answers.RETURNS_DEFAULTS.answer(inv);
        });
        Category activeSubWithInactiveParent = mock(Category.class, inv -> switch (inv.getMethod().getName()) {
            case "getId" -> 100L;
            case "getName" -> "SubOld";
            case "getParent" -> inactiveCat;
            case "isActive" -> true;
            default -> org.mockito.Answers.RETURNS_DEFAULTS.answer(inv);
        });
        Category activeSubWithActiveParent = mock(Category.class, inv -> switch (inv.getMethod().getName()) {
            case "getId" -> 101L;
            case "getName" -> "SubActive";
            case "getParent" -> category;
            case "isActive" -> true;
            default -> org.mockito.Answers.RETURNS_DEFAULTS.answer(inv);
        });

        // create: inactive category and inactive parent
        when(categoryService.getOwnedCategory(ownerId, 99L)).thenReturn(inactiveCat);
        assertThrows(com.expensetracker.exception.BadRequestException.class,
                () -> ruleService.create(ownerId, new RuleRequest("x", 99L, true)));

        when(categoryService.getOwnedCategory(ownerId, 100L)).thenReturn(activeSubWithInactiveParent);
        assertThrows(com.expensetracker.exception.BadRequestException.class,
                () -> ruleService.create(ownerId, new RuleRequest("x", 100L, true)));

        // create: active sub-category with active parent and null keyword
        when(categoryService.getOwnedCategory(ownerId, 101L)).thenReturn(activeSubWithActiveParent);
        when(ruleRepository.existsByCategoryId(101L)).thenReturn(false);
        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(ruleRepository.save(any(Rule.class))).thenAnswer(inv -> inv.getArgument(0));
        RuleResponse created = ruleService.create(ownerId, new RuleRequest(null, 101L, true));
        assertEquals("", created.keyword());
        assertTrue(created.active());

        // update: inactive category and inactive parent
        Rule existingRule = mockRule(ruleId, ownerId, "old", category, true);
        when(ruleRepository.findByIdWithCategory(ruleId)).thenReturn(Optional.of(existingRule));
        assertThrows(com.expensetracker.exception.BadRequestException.class,
                () -> ruleService.update(ownerId, ruleId, new RuleRequest("x", 99L, true)));
        assertThrows(com.expensetracker.exception.BadRequestException.class,
                () -> ruleService.update(ownerId, ruleId, new RuleRequest("x", 100L, true)));

        // update: active sub-category with active parent and null keyword
        when(ruleRepository.existsByCategoryIdAndIdNot(101L, ruleId)).thenReturn(false);
        RuleResponse updated = ruleService.update(ownerId, ruleId, new RuleRequest(null, 101L, true));
        assertNotNull(updated);

        // delete: inactive category and inactive parent
        Rule ruleInactiveCat = mockRule(201L, ownerId, "a", inactiveCat, true);
        Rule ruleInactiveParent = mockRule(202L, ownerId, "b", activeSubWithInactiveParent, true);
        Rule ruleActiveSub = mockRule(203L, ownerId, "c", activeSubWithActiveParent, true);
        when(ruleRepository.findByIdWithCategory(201L)).thenReturn(Optional.of(ruleInactiveCat));
        when(ruleRepository.findByIdWithCategory(202L)).thenReturn(Optional.of(ruleInactiveParent));
        when(ruleRepository.findByIdWithCategory(203L)).thenReturn(Optional.of(ruleActiveSub));

        assertThrows(ConflictException.class, () -> ruleService.delete(ownerId, 201L));
        assertThrows(ConflictException.class, () -> ruleService.delete(ownerId, 202L));
        ruleService.delete(ownerId, 203L);
        verify(ruleRepository).delete(ruleActiveSub);

        // list: effectiveActive branches
        Rule ruleStoredInactive = mockRule(204L, ownerId, "d", category, false);
        when(ruleRepository.findByOwnerIdWithCategory(ownerId))
                .thenReturn(List.of(ruleInactiveCat, ruleInactiveParent, ruleActiveSub, ruleStoredInactive));
        List<RuleResponse> list = ruleService.list(ownerId);
        assertFalse(list.get(0).active());
        assertFalse(list.get(1).active());
        assertTrue(list.get(2).active());
        assertFalse(list.get(3).active());
    }
}
