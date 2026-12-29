
package com.expensetracker.service;

import com.expensetracker.dto.ExpenseDtos.CursorPageResponse;
import com.expensetracker.dto.ExpenseDtos.ExpenseRequest;
import com.expensetracker.dto.ExpenseDtos.ExpenseResponse;
import com.expensetracker.entity.*;
import com.expensetracker.exception.*;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.ExpenseRepository;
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
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock private ExpenseRepository expenseRepository;
    @Mock private CategoryService categoryService;
    @Mock private CategoryRepository categoryRepository;
    @Mock private RuleRepository ruleRepository;
    @Mock private UserRepository userRepository;
    @Mock private CategorizationStrategy categorizationStrategy;

    @InjectMocks
    private ExpenseService expenseService;

    private User owner;
    private Category category;

    private final Long ownerId = 1L;
    private final Long expenseId = 10L;
    private final Long categoryId = 5L;
    private final LocalDate today = LocalDate.of(2026, 12, 27);

    @BeforeEach
    void setUp() {
        owner = mock(User.class, invocation -> {
            if (invocation.getMethod().getName().equals("getId")) {
                return ownerId;
            }
            return RETURNS_DEFAULTS.answer(invocation);
        });

        category = mockCategory(categoryId, "Food", "#FF0000");
    }

    // =========================================================
    // CREATE
    // =========================================================

    @Test
    void createWithExplicitCategorySuccessfullyTest() {
        prepareCategoryCreation(category, Role.ADMIN);
        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest("  Lunch  ", new BigDecimal("250"), today, categoryId)
        );

        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(captor.capture());

        Expense saved = captor.getValue();

        assertEquals("Lunch", saved.getDescription());
        assertEquals(new BigDecimal("250.00"), saved.getAmount());
        assertEquals("INR", saved.getCurrency());
        assertEquals(today, saved.getSpentOn());
        assertEquals(category, saved.getCategory());
        assertEquals(CategorySource.USER, saved.getSetBy());
        assertNull(saved.getRule());

        assertEquals(ownerId, response.ownerId());
        assertEquals(categoryId, response.categoryId());
        assertEquals("Food", response.categoryName());
    }

    @Test
    void createWithoutCategoryAndNoMatchingRuleTest() {
        prepareOwnerForAutomaticCategorization(null);
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of());

        CategorizationResult noMatch = CategorizationResult.noMatch();
        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(noMatch);

        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest("Unknown purchase", new BigDecimal("100"), today, null)
        );

        assertNull(response.categoryId());

        verify(categorizationStrategy, times(2))
                .match(eq("Unknown purchase"), anyList());
    }

    @Test
    void createWithNullOwnerLookupUsesReferenceOwnerTest() {
        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(userRepository.findById(ownerId)).thenReturn(Optional.empty());
        when(owner.getAssignedCategory()).thenReturn(null);
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of());

        CategorizationResult noMatch = CategorizationResult.noMatch();
        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(noMatch);

        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest("Purchase", new BigDecimal("50"), today, null)
        );

        assertEquals(ownerId, response.ownerId());
    }

    @Test
    void createRejectsNullAmountTest() {
        assertThrows(BadRequestException.class, () ->
                expenseService.create(ownerId,
                        new ExpenseRequest("Purchase", null, today, null)));

        verifyNoInteractions(userRepository, expenseRepository);
    }

    @Test
    void createRejectsAmountWithMoreThanTwoDecimalPlacesTest() {
        assertThrows(BadRequestException.class, () ->
                expenseService.create(ownerId,
                        new ExpenseRequest("Purchase", new BigDecimal("10.123"), today, null)));

        verifyNoInteractions(userRepository, expenseRepository);
    }

    @Test
    void createRejectsZeroAmountTest() {
        assertThrows(BadRequestException.class, () ->
                expenseService.create(ownerId,
                        new ExpenseRequest("Purchase", BigDecimal.ZERO, today, null)));

        verifyNoInteractions(userRepository);
    }

    @Test
    void createRejectsNegativeAmountTest() {
        assertThrows(BadRequestException.class, () ->
                expenseService.create(ownerId,
                        new ExpenseRequest("Purchase", new BigDecimal("-10"), today, null)));

        verifyNoInteractions(userRepository);
    }

    @Test
    void createRejectsCategoryThatDoesNotExistTest() {
        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                expenseService.create(ownerId,
                        new ExpenseRequest("Lunch", new BigDecimal("100"), today, categoryId)));

        verify(expenseRepository, never()).save(any());
    }

    @Test
    void createRejectsCategoryOwnedByAnotherUserTest() {
        User categoryOwner = mock(User.class);
        when(categoryOwner.getId()).thenReturn(99L);

        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getRole()).thenReturn(Role.USER);
        when(owner.getAssignedCategory()).thenReturn(null);
        doReturn(categoryOwner).when(category).getOwner();

        assertThrows(ForbiddenAccessException.class, () ->
                expenseService.create(ownerId,
                        new ExpenseRequest("Lunch", new BigDecimal("100"), today, categoryId)));

        verify(expenseRepository, never()).save(any());
    }

    @Test
    void createAllowsUsersAssignedMainCategoryTest() {
        Category assigned = mockCategory(100L, "Food", "#00FF00");
        Category child = mockCategory(categoryId, "Lunch", "#FF0000");

        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(child));
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getRole()).thenReturn(Role.USER);
        when(owner.getAssignedCategory()).thenReturn(assigned);
        when(child.getParent()).thenReturn(assigned);

        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest("Lunch", new BigDecimal("100"), today, categoryId)
        );

        assertEquals(categoryId, response.categoryId());
    }

    @Test
    void createAllowsUserToSelectOwnCategoryTest() {
        doReturn(owner).when(category).getOwner();
        prepareCategoryCreation(category, Role.USER);
        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest("Lunch", new BigDecimal("100"), today, categoryId)
        );

        assertEquals(categoryId, response.categoryId());
    }

    @Test
    void createAllowsAssignedCategoryItselfTest() {
        Category assigned = mockCategory(categoryId, "Food", "#00FF00");

        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(assigned));
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getRole()).thenReturn(Role.USER);
        when(owner.getAssignedCategory()).thenReturn(assigned);

        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest("Lunch", new BigDecimal("100"), today, categoryId)
        );

        assertEquals(categoryId, response.categoryId());
    }

    @Test
    void createRejectsUnrelatedCategoryWhenUserHasAssignedCategoryTest() {
        Category assigned = mockCategory(10L, "Food", "#FF0000");
        Category unrelated = mockCategory(20L, "Travel", "#00FF00");
        User categoryOwner = mock(User.class);

        when(categoryOwner.getId()).thenReturn(2L);
        doReturn(categoryOwner).when(unrelated).getOwner();

        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(categoryRepository.findById(20L)).thenReturn(Optional.of(unrelated));
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getRole()).thenReturn(Role.USER);
        when(owner.getAssignedCategory()).thenReturn(assigned);

        assertThrows(ForbiddenAccessException.class, () ->
                expenseService.create(ownerId,
                        new ExpenseRequest("Flight ticket",
                                new BigDecimal("500"), today, 20L)));

        verify(expenseRepository, never()).save(any());
    }

    @Test
    void createRejectsForeignCategoryWhenUserLookupReturnsEmptyTest() {
        User categoryOwner = mock(User.class);
        when(categoryOwner.getId()).thenReturn(99L);
        doReturn(categoryOwner).when(category).getOwner();

        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(userRepository.findById(ownerId)).thenReturn(Optional.empty());

        assertThrows(ForbiddenAccessException.class, () ->
                expenseService.create(ownerId,
                        new ExpenseRequest("Lunch", new BigDecimal("100"), today, categoryId)));
    }

    @Test
    void createMatchesSubCategoryRuleSuccessfullyTest() {
        Category assigned = mockCategory(100L, "Food", "#00FF00");
        Category sub = mockCategory(101L, "Lunch", "#FF0000");
        when(sub.getParent()).thenReturn(assigned);

        Rule rule = mock(Rule.class);
        when(rule.getCategory()).thenReturn(sub);

        // Create the result before Mockito stubbing.
        CategorizationResult matchedResult = CategorizationResult.matched(rule);

        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getAssignedCategory()).thenReturn(assigned);
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of(rule));
        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(matchedResult);

        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest("Lunch purchase", new BigDecimal("100"), today, null)
        );

        assertEquals(101L, response.categoryId());

        verify(categorizationStrategy, times(1))
                .match(eq("Lunch purchase"), anyList());
    }

    @Test
    void createFallsBackToMainCategoryWhenSubCategoryDoesNotMatchTest() {
        Category sub = mockCategory(101L, "Lunch", "#FF0000");
        Category main = mockCategory(100L, "Food", "#00FF00");
        when(sub.getParent()).thenReturn(main);

        Rule subRule = mock(Rule.class);
        Rule mainRule = mock(Rule.class);
        when(subRule.getCategory()).thenReturn(sub);
        when(mainRule.getCategory()).thenReturn(main);

        CategorizationResult noMatch = CategorizationResult.noMatch();
        CategorizationResult mainMatch = CategorizationResult.matched(mainRule);

        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getAssignedCategory()).thenReturn(null);
        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of(subRule, mainRule));
        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(noMatch, mainMatch);

        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest("Food purchase", new BigDecimal("200"), today, null)
        );

        assertEquals(100L, response.categoryId());

        verify(categorizationStrategy, times(2))
                .match(eq("Food purchase"), anyList());
    }

    @Test
    void createAssignedCategoryFilteringExcludesUnrelatedRulesTest() {
        Category assigned = mockCategory(10L, "Food", "#FF0000");
        Category unrelated = mockCategory(20L, "Travel", "#00FF00");

        Rule unrelatedRule = mock(Rule.class);
        when(unrelatedRule.getCategory()).thenReturn(unrelated);

        // create() first obtains a reference to the owner.
        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getAssignedCategory()).thenReturn(assigned);
        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of(unrelatedRule));

        CategorizationResult noMatch = CategorizationResult.noMatch();
        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(noMatch);

        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest(
                        "Some description",
                        new BigDecimal("100.00"),
                        today,
                        null
                )
        );

        assertNotNull(response);

        ArgumentCaptor<List<Rule>> rulesCaptor =
                ArgumentCaptor.forClass(List.class);

        verify(categorizationStrategy, times(2))
                .match(anyString(), rulesCaptor.capture());

        assertTrue(rulesCaptor.getAllValues().get(0).isEmpty());
        assertTrue(rulesCaptor.getAllValues().get(1).isEmpty());
    }

    @Test
    void createIncludesAssignedMainCategoryRuleTest() {
        Category assigned = mockCategory(100L, "Food", "#00FF00");

        Rule mainRule = mock(Rule.class);
        when(mainRule.getCategory()).thenReturn(assigned);

        CategorizationResult noMatch = CategorizationResult.noMatch();
        CategorizationResult matchedResult = CategorizationResult.matched(mainRule);

        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getAssignedCategory()).thenReturn(assigned);
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of(mainRule));

        // First call checks subcategory rules; second checks main-category rules.
        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(noMatch, matchedResult);

        saveExpense();

        ExpenseResponse response = expenseService.create(
                ownerId,
                new ExpenseRequest("Food purchase", new BigDecimal("200"), today, null)
        );

        assertEquals(100L, response.categoryId());

        verify(categorizationStrategy, times(2))
                .match(eq("Food purchase"), anyList());
    }

    @Test
    void createExcludesRuleWhoseParentIsNotAssignedCategoryTest() {
        Category assigned = mockCategory(100L, "Food", "#00FF00");
        Category otherParent = mockCategory(200L, "Travel", "#0000FF");
        Category unrelatedChild = mockCategory(201L, "Flight", "#FF0000");
        when(unrelatedChild.getParent()).thenReturn(otherParent);

        Rule unrelatedRule = mock(Rule.class);
        when(unrelatedRule.getCategory()).thenReturn(unrelatedChild);

        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getAssignedCategory()).thenReturn(assigned);
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of(unrelatedRule));

        CategorizationResult noMatch = CategorizationResult.noMatch();
        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(noMatch);

        saveExpense();

        expenseService.create(ownerId,
                new ExpenseRequest("Flight purchase", new BigDecimal("200"), today, null));

        ArgumentCaptor<List<Rule>> captor = ArgumentCaptor.forClass(List.class);

        verify(categorizationStrategy, times(2))
                .match(eq("Flight purchase"), captor.capture());

        List<List<Rule>> capturedLists = captor.getAllValues();

        assertEquals(2, capturedLists.size());
        assertTrue(capturedLists.get(0).isEmpty());
        assertTrue(capturedLists.get(1).isEmpty());
    }

    // =========================================================
    // LIST / PAGINATION
    // =========================================================

    @Test
    void listReturnsExpensesForNormalUserTest() {
        Expense expense = mockExpense(expenseId, ownerId, null);
        stubNormalList(List.of(expense));

        CursorPageResponse<ExpenseResponse> response = listNormal(
                null, null, null, null, null, null, null, null, null, 20
        );

        assertEquals(1, response.items().size());
        assertFalse(response.hasNext());
        assertNull(response.nextCursor());
    }

    @Test
    void listReturnsEmptyResultTest() {
        stubNormalList(List.of());

        CursorPageResponse<ExpenseResponse> response = listNormal(
                null, null, null, null, null, null, null, null, null, 20
        );

        assertTrue(response.items().isEmpty());
        assertFalse(response.hasNext());
        assertNull(response.nextCursor());
    }

    @Test
    void listCreatesNextCursorWhenMoreResultsExistTest() {
        Expense first = mockExpense(10L, ownerId, null);
        Expense second = mockExpense(9L, ownerId, null);
        stubNormalList(List.of(first, second));

        CursorPageResponse<ExpenseResponse> response = listNormal(
                null, null, null, null, null, null, null, null, null, 1
        );

        assertEquals(1, response.items().size());
        assertTrue(response.hasNext());
        assertNotNull(response.nextCursor());
    }

    @Test
    void listClampsPageSizeToMaximumTest() {
        stubNormalList(List.of());

        listNormal(null, null, null, null, null, null, null, null, null, 500);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(expenseRepository).findCursorPage(
                eq(ownerId), any(), any(), any(), any(), any(), any(), any(), any(),
                captor.capture()
        );

        assertEquals(101, captor.getValue().getPageSize());
    }

    @Test
    void listClampsPageSizeToMinimumTest() {
        stubNormalList(List.of());

        listNormal(null, null, null, null, null, null, null, null, null, 0);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(expenseRepository).findCursorPage(
                eq(ownerId), any(), any(), any(), any(), any(), any(), any(), any(),
                captor.capture()
        );

        assertEquals(2, captor.getValue().getPageSize());
    }

    @Test
    void listUsesDefaultPageSizeWhenSizeIsNullTest() {
        stubNormalList(List.of());

        listNormal(null, null, null, null, null, null, null, null, null, null);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(expenseRepository).findCursorPage(
                eq(ownerId), any(), any(), any(), any(), any(), any(), any(), any(),
                captor.capture()
        );

        assertEquals(21, captor.getValue().getPageSize());
    }

    @Test
    void listUsesGlobalRepositoryForAdminTest() {
        when(expenseRepository.findCursorPageGlobal(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(Pageable.class)
        )).thenReturn(List.of());

        expenseService.list(ownerId, true, null, null, null, "  John  ", true,
                new BigDecimal("10"), new BigDecimal("100"), "  food  ", null, 10);

        verify(expenseRepository).findCursorPageGlobal(
                isNull(), isNull(), isNull(), eq("John"), eq(true),
                eq(new BigDecimal("10")), eq(new BigDecimal("100")), eq("food"),
                isNull(), isNull(), any(Pageable.class)
        );
    }

    @Test
    void listRejectsInvalidDateRangeTest() {
        assertThrows(BadRequestException.class, () ->
                expenseService.list(ownerId, false, today, today.minusDays(1),
                        null, null, null, null, null, null, null, null));

        verifyNoInteractions(expenseRepository);
    }

    @Test
    void listWithFromDateOnlyTest() {
        stubNormalList(List.of());

        listNormal(today, null, null, null, null, null, null, null, null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), eq(today), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), any(Pageable.class)
        );
    }

    @Test
    void listWithToDateOnlyTest() {
        stubNormalList(List.of());

        listNormal(null, today, null, null, null, null, null, null, null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), isNull(), eq(today), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), any(Pageable.class)
        );
    }

    @Test
    void listWithValidDateRangeTest() {
        stubNormalList(List.of());

        listNormal(today.minusDays(5), today, null, null, null,
                null, null, null, null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), eq(today.minusDays(5)), eq(today), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)
        );
    }

    @Test
    void listRejectsInvalidAmountRangeTest() {
        assertThrows(BadRequestException.class, () ->
                expenseService.list(ownerId, false, null, null, null, null, null,
                        new BigDecimal("500"), new BigDecimal("100"), null, null, null));

        verifyNoInteractions(expenseRepository);
    }

    @Test
    void listWithMinAmountOnlyTest() {
        stubNormalList(List.of());

        listNormal(null, null, null, null, null,
                new BigDecimal("10"), null, null, null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), isNull(), isNull(), isNull(), eq(new BigDecimal("10")),
                isNull(), isNull(), isNull(), isNull(), any(Pageable.class)
        );
    }

    @Test
    void listWithMaxAmountOnlyTest() {
        stubNormalList(List.of());

        listNormal(null, null, null, null, null,
                null, new BigDecimal("100"), null, null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), isNull(), isNull(), isNull(), isNull(),
                eq(new BigDecimal("100")), isNull(), isNull(), isNull(),
                any(Pageable.class)
        );
    }

    @Test
    void listWithValidAmountRangeTest() {
        stubNormalList(List.of());

        listNormal(null, null, null, null, null,
                new BigDecimal("10"), new BigDecimal("100"), null, null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), isNull(), isNull(), isNull(), eq(new BigDecimal("10")),
                eq(new BigDecimal("100")), isNull(), isNull(), isNull(),
                any(Pageable.class)
        );
    }

    @Test
    void listDecodesValidCursorTest() {
        String cursor = Base64.getUrlEncoder().withoutPadding()
                .encodeToString((today + "|10").getBytes(StandardCharsets.UTF_8));
        stubNormalList(List.of());

        listNormal(null, null, null, null, null, null, null, cursor, null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), eq(today), eq(10L), any(Pageable.class)
        );
    }

    @Test
    void listRejectsInvalidBase64CursorTest() {
        assertThrows(BadRequestException.class, () ->
                listNormal(null, null, null, null, null, null, null,
                        "%%%invalid%%%", null, 20));

        verifyNoInteractions(expenseRepository);
    }

    @Test
    void listRejectsCursorWithoutSeparatorTest() {
        String cursor = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("invalid".getBytes(StandardCharsets.UTF_8));

        assertThrows(BadRequestException.class, () ->
                listNormal(null, null, null, null, null, null, null, cursor, null, 20));

        verifyNoInteractions(expenseRepository);
    }

    @Test
    void listTreatsBlankCursorAsNoCursorTest() {
        stubNormalList(List.of());

        listNormal(null, null, null, null, null, null, null, "   ", null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), any(Pageable.class)
        );
    }

    @Test
    void listNormalizesBlankSearchToNullTest() {
        stubNormalList(List.of());

        listNormal(null, null, null, null, "   ", null, null, null, null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), any(Pageable.class)
        );
    }

    @Test
    void listHandlesNullUserNameTest() {
        stubNormalList(List.of());

        listNormal(null, null, null, null, null, null, null, null, null, 20);

        verify(expenseRepository).findCursorPage(
                eq(ownerId), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), any(Pageable.class)
        );
    }

    @Test
    void listNormalizesBlankUserNameTest() {
        when(expenseRepository.findCursorPageGlobal(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(Pageable.class)
        )).thenReturn(List.of());

        expenseService.list(ownerId, true, null, null, null, "   ", null,
                null, null, null, null, 20);

        verify(expenseRepository).findCursorPageGlobal(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), any(Pageable.class)
        );
    }

    // =========================================================
    // GET BY ID
    // =========================================================

    @Test
    void getByIdReturnsExpenseForOwnerTest() {
        Expense expense = mockExpense(expenseId, ownerId, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        ExpenseResponse response = expenseService.getById(ownerId, expenseId, false);

        assertEquals(expenseId, response.id());
        assertEquals(ownerId, response.ownerId());
    }

    @Test
    void getByIdReturnsExpenseForAdminTest() {
        Expense expense = mockExpense(expenseId, 2L, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        ExpenseResponse response = expenseService.getById(ownerId, expenseId, true);

        assertEquals(expenseId, response.id());
    }

    @Test
    void getByIdThrowsWhenExpenseDoesNotExistTest() {
        when(expenseRepository.findByIdWithCategory(expenseId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> expenseService.getById(ownerId, expenseId, false));
    }

    @Test
    void getByIdAdminThrowsWhenExpenseDoesNotExistTest() {
        when(expenseRepository.findByIdWithCategory(expenseId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> expenseService.getById(ownerId, expenseId, true));
    }

    @Test
    void getByIdRejectsAnotherUsersExpenseTest() {
        Expense expense = mockExpense(expenseId, 2L, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        assertThrows(ForbiddenAccessException.class,
                () -> expenseService.getById(ownerId, expenseId, false));
    }

    @Test
    void getByIdReturnsRuleIdWhenExpenseHasRuleTest() {
        Expense expense = mockExpense(expenseId, ownerId, category);
        Rule rule = mock(Rule.class);
        when(rule.getId()).thenReturn(77L);
        when(expense.getRule()).thenReturn(rule);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        ExpenseResponse response = expenseService.getById(ownerId, expenseId, false);

        assertEquals(77L, response.ruleId());
        assertEquals(categoryId, response.categoryId());
    }

    // =========================================================
    // UPDATE
    // =========================================================

    @Test
    void updateNormalUserExpenseSuccessfullyTest() {
        Expense expense = mockExpense(expenseId, ownerId, category);
        when(expense.isApproved()).thenReturn(false);
        when(expense.getSetBy()).thenReturn(CategorySource.USER);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));
        when(expenseRepository.save(expense)).thenReturn(expense);

        ExpenseRequest request = new ExpenseRequest(
                "  Updated lunch  ", new BigDecimal("350"), today.minusDays(1), null
        );

        expenseService.update(ownerId, expenseId, request, false);

        verify(expense).setDescription("Updated lunch");
        verify(expense).setAmount(new BigDecimal("350.00"));
        verify(expense).setSpentOn(today.minusDays(1));
        verify(expenseRepository).save(expense);
    }

    @Test
    void updatePreservesManualCategoryWhenCategoryIdIsNullTest() {
        Expense expense = mockExpense(expenseId, ownerId, category);
        when(expense.getSetBy()).thenReturn(CategorySource.USER);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));
        when(expenseRepository.save(expense)).thenReturn(expense);

        ExpenseRequest request = new ExpenseRequest(
                "Updated grocery", new BigDecimal("300"), today, null
        );

        expenseService.update(ownerId, expenseId, request, false);

        verify(expense).setDescription("Updated grocery");
        verify(expense, never()).setCategory(any());
        verifyNoInteractions(categorizationStrategy);
        verify(expenseRepository).save(expense);
    }

    @Test
    void updateRejectsApprovedExpenseTest() {
        Expense expense = mockExpense(expenseId, ownerId, category);
        when(expense.isApproved()).thenReturn(true);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        assertThrows(ConflictException.class, () ->
                expenseService.update(ownerId, expenseId,
                        new ExpenseRequest("Updated", new BigDecimal("100"), today, null), false));

        verify(expenseRepository, never()).save(any());
    }

    @Test
    void updateRejectsExpenseOwnedByAnotherUserTest() {
        Expense expense = mockExpense(expenseId, 2L, category);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        assertThrows(ForbiddenAccessException.class, () ->
                expenseService.update(ownerId, expenseId,
                        new ExpenseRequest("Updated", new BigDecimal("100"), today, null), false));

        verify(expenseRepository, never()).save(any());
    }

    @Test
    void updateThrowsWhenExpenseDoesNotExistTest() {
        when(expenseRepository.findByIdWithCategory(expenseId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                expenseService.update(ownerId, expenseId,
                        new ExpenseRequest("Updated", new BigDecimal("100"), today, null), false));
    }

    @Test
    void updateWithExplicitCategorySuccessfullyTest() {
        Expense expense = mockExpense(expenseId, ownerId, null);

        when(expense.isApproved()).thenReturn(false);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        when(categoryRepository.findById(categoryId))
                .thenReturn(Optional.of(category));
        when(userRepository.findById(ownerId))
                .thenReturn(Optional.of(owner));
        when(owner.getRole()).thenReturn(Role.ADMIN);

        when(expenseRepository.save(expense)).thenReturn(expense);

        expenseService.update(ownerId, expenseId,
                new ExpenseRequest("Updated", new BigDecimal("100"), today, categoryId), false);

        verify(expense).setCategory(category);
        verify(expense).setSetBy(CategorySource.USER);
        verify(expense).setRule(null);
    }

    @Test
    void updateAdminExpenseWithCategoryTest() {
        Expense expense = mockExpense(expenseId, 2L, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));
        when(categoryService.getOwnedCategory(ownerId, categoryId)).thenReturn(category);
        when(expenseRepository.save(expense)).thenReturn(expense);

        expenseService.update(ownerId, expenseId,
                new ExpenseRequest("Admin update", new BigDecimal("500"), today, categoryId), true);

        verify(expense).setCategory(category);
        verify(expense).setSetBy(CategorySource.USER);
        verify(expense).setRule(null);
    }

    @Test
    void updateAdminExpenseWithoutCategoryTest() {
        Expense expense = mockExpense(expenseId, 2L, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));
        when(expenseRepository.save(expense)).thenReturn(expense);

        expenseService.update(ownerId, expenseId,
                new ExpenseRequest("Admin update", new BigDecimal("500"), today, null), true);

        verify(expense, never()).setCategory(any());
        verify(expenseRepository).save(expense);
    }

    @Test
    void updateAdminThrowsWhenExpenseDoesNotExistTest() {
        when(expenseRepository.findByIdWithCategory(expenseId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                expenseService.update(ownerId, expenseId,
                        new ExpenseRequest("Updated", new BigDecimal("100"), today, null), true));
    }

    @Test
    void updateRuleCategorizedExpenseWithoutMatchingRuleClearsCategoryTest() {
        Expense expense = mockExpense(expenseId, ownerId, category);
        when(expense.isApproved()).thenReturn(false);
        when(expense.getSetBy()).thenReturn(CategorySource.RULE);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of());

        CategorizationResult noMatch = CategorizationResult.noMatch();
        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(noMatch);

        when(expenseRepository.save(expense)).thenReturn(expense);

        expenseService.update(ownerId, expenseId,
                new ExpenseRequest("Changed description", new BigDecimal("200"), today, null), false);

        verify(expense).setCategory(null);
        verify(expense).setRule(null);
        verify(expense).setSetBy(CategorySource.USER);
        verify(categorizationStrategy, times(2)).match(anyString(), anyList());
    }

    @Test
    void updateAutomaticallyMatchesMainCategoryRuleTest() {
        Category sub = mockCategory(101L, "Lunch", "#FF0000");
        Category main = mockCategory(100L, "Food", "#00FF00");
        when(sub.getParent()).thenReturn(main);

        Rule subRule = mock(Rule.class);
        Rule mainRule = mock(Rule.class);
        when(subRule.getCategory()).thenReturn(sub);
        when(mainRule.getCategory()).thenReturn(main);

        CategorizationResult noMatch = CategorizationResult.noMatch();
        CategorizationResult mainMatch = CategorizationResult.matched(mainRule);

        Expense expense = mockExpense(expenseId, ownerId, null);
        when(expense.isApproved()).thenReturn(false);
        when(expense.getSetBy()).thenReturn(CategorySource.RULE);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));
        when(ruleRepository.findAllActiveWithCategory())
                .thenReturn(List.of(subRule, mainRule));
        when(categorizationStrategy.match(anyString(), anyList()))
                .thenReturn(noMatch, mainMatch);
        when(expenseRepository.save(expense)).thenReturn(expense);

        expenseService.update(ownerId, expenseId,
                new ExpenseRequest("Updated food", new BigDecimal("250"), today, null), false);

        verify(expense).setCategory(main);
        verify(expense).setRule(mainRule);
        verify(expense).setSetBy(CategorySource.RULE);
        verify(categorizationStrategy, times(2)).match(anyString(), anyList());
    }

    @Test
    void updateRejectsInvalidAmountTest() {
        Expense expense = mockExpense(expenseId, ownerId, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        assertThrows(BadRequestException.class, () ->
                expenseService.update(ownerId, expenseId,
                        new ExpenseRequest("Updated", new BigDecimal("-5"), today, null), false));

        verify(expenseRepository, never()).save(any());
    }

    // =========================================================
    // DELETE
    // =========================================================

    @Test
    void deleteNormalUserExpenseSuccessfullyTest() {
        Expense expense = mockExpense(expenseId, ownerId, null);
        when(expense.isApproved()).thenReturn(false);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        expenseService.delete(ownerId, expenseId, false);

        verify(expenseRepository).delete(expense);
    }

    @Test
    void deleteAdminExpenseSuccessfullyTest() {
        Expense expense = mockExpense(expenseId, 2L, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        expenseService.delete(ownerId, expenseId, true);

        verify(expenseRepository).delete(expense);
    }

    @Test
    void deleteAdminThrowsWhenExpenseDoesNotExistTest() {
        when(expenseRepository.findByIdWithCategory(expenseId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> expenseService.delete(ownerId, expenseId, true));
    }

    @Test
    void deleteRejectsApprovedExpenseTest() {
        Expense expense = mockExpense(expenseId, ownerId, null);
        when(expense.isApproved()).thenReturn(true);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        assertThrows(ConflictException.class,
                () -> expenseService.delete(ownerId, expenseId, false));

        verify(expenseRepository, never()).delete(any());
    }

    @Test
    void deleteRejectsExpenseOwnedByAnotherUserTest() {
        Expense expense = mockExpense(expenseId, 2L, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));

        assertThrows(ForbiddenAccessException.class,
                () -> expenseService.delete(ownerId, expenseId, false));

        verify(expenseRepository, never()).delete(any());
    }

    @Test
    void deleteThrowsWhenExpenseDoesNotExistTest() {
        when(expenseRepository.findByIdWithCategory(expenseId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> expenseService.delete(ownerId, expenseId, false));

        verify(expenseRepository, never()).delete(any());
    }

    // =========================================================
    // APPROVAL
    // =========================================================

    @Test
    void setApprovedSuccessfullyTest() {
        Expense expense = mockExpense(expenseId, ownerId, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));
        when(expenseRepository.save(expense)).thenReturn(expense);

        ExpenseResponse response = expenseService.setApproved(expenseId, true);

        verify(expense).setApproved(true);
        assertEquals(expenseId, response.id());
    }

    @Test
    void setApprovedCanSetFalseTest() {
        Expense expense = mockExpense(expenseId, ownerId, null);
        when(expenseRepository.findByIdWithCategory(expenseId))
                .thenReturn(Optional.of(expense));
        when(expenseRepository.save(expense)).thenReturn(expense);

        expenseService.setApproved(expenseId, false);

        verify(expense).setApproved(false);
    }

    @Test
    void setApprovedThrowsWhenExpenseDoesNotExistTest() {
        when(expenseRepository.findByIdWithCategory(expenseId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> expenseService.setApproved(expenseId, true));

        verify(expenseRepository, never()).save(any());
    }

    // =========================================================
    // HELPERS
    // =========================================================

    private void prepareOwnerForAutomaticCategorization(Category assigned) {
        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getAssignedCategory()).thenReturn(assigned);
    }

    private void prepareCategoryCreation(Category selected, Role role) {
        when(userRepository.getReferenceById(ownerId)).thenReturn(owner);
        when(categoryRepository.findById(selected.getId())).thenReturn(Optional.of(selected));
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(owner.getRole()).thenReturn(role);
    }

    private void saveExpense() {
        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void stubNormalList(List<Expense> results) {
        when(expenseRepository.findCursorPage(
                eq(ownerId), any(), any(), any(), any(), any(), any(), any(), any(),
                any(Pageable.class)
        )).thenReturn(results);
    }

    private CursorPageResponse<ExpenseResponse> listNormal(
            LocalDate fromDate,
            LocalDate toDate,
            Long categoryId,
            String userName,
            String search,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String cursor,
            String unused,
            Integer size
    ) {
        String effectiveCursor = cursor != null ? cursor : unused;

        return expenseService.list(
                ownerId,
                false,
                fromDate,
                toDate,
                categoryId,
                userName,
                null,
                minAmount,
                maxAmount,
                search,
                effectiveCursor,
                size
        );
    }

    private Category mockCategory(Long id, String name, String color) {
        return mock(Category.class, invocation -> switch (invocation.getMethod().getName()) {
            case "getId" -> id;
            case "getName" -> name;
            case "getColor" -> color;
            case "isActive" -> true;
            default -> RETURNS_DEFAULTS.answer(invocation);
        });
    }

    private Expense mockExpense(Long id, Long expenseOwnerId, Category expenseCategory) {
        User expenseOwner = mock(User.class, invocation -> {
            if (invocation.getMethod().getName().equals("getId")) {
                return expenseOwnerId;
            }
            return RETURNS_DEFAULTS.answer(invocation);
        });

        return mock(Expense.class, invocation -> switch (invocation.getMethod().getName()) {
            case "getId" -> id;
            case "getOwner" -> expenseOwner;
            case "getDescription" -> "Test expense";
            case "getAmount" -> new BigDecimal("100.00");
            case "getCurrency" -> "INR";
            case "getSpentOn" -> today;
            case "getCategory" -> expenseCategory;
            case "getSetBy" -> CategorySource.USER;
            case "getRule" -> null;
            case "isApproved" -> false;
            case "getCreatedAt" -> Instant.now();
            default -> RETURNS_DEFAULTS.answer(invocation);
        });
    }

    @Test
    void killSurvivedMutantsInCreateListUpdateAndCursorTest() {
        // 1) Kill lambda$create$1 / lambda$create$2 by asserting exact filtered rule lists
        Category mainCat = mockCategory(20L, "Food", "#16A34A");
        Category subCat = mock(Category.class, invocation -> switch (invocation.getMethod().getName()) {
            case "getId" -> 21L;
            case "getName" -> "Lunch";
            case "getColor" -> "#22C55E";
            case "getParent" -> mainCat;
            default -> RETURNS_DEFAULTS.answer(invocation);
        });
        Rule mainRule = mock(Rule.class);
        when(mainRule.getCategory()).thenReturn(mainCat);
        Rule subRule = mock(Rule.class);
        when(subRule.getCategory()).thenReturn(subCat);

        User assignedOwner = mock(User.class, invocation -> switch (invocation.getMethod().getName()) {
            case "getId" -> ownerId;
            case "getAssignedCategory" -> mainCat;
            default -> RETURNS_DEFAULTS.answer(invocation);
        });
        when(userRepository.getReferenceById(ownerId)).thenReturn(assignedOwner);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(assignedOwner));
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of(mainRule, subRule));
        when(categorizationStrategy.match(eq("meal"), anyList())).thenReturn(CategorizationResult.noMatch());
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> inv.getArgument(0));

        expenseService.create(ownerId, new ExpenseRequest("meal", new BigDecimal("50.00"), today, null));
        verify(categorizationStrategy).match("meal", List.of(subRule));
        verify(categorizationStrategy).match("meal", List.of(mainRule));

        // 2) Kill list boundary mutants: minAmount == maxAmount allowed
        when(expenseRepository.findCursorPage(eq(ownerId), isNull(), isNull(), isNull(),
                eq(new BigDecimal("10.00")), eq(new BigDecimal("10.00")), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(List.of());
        assertFalse(expenseService.list(ownerId, false, null, null, null, null, null,
                new BigDecimal("10.00"), new BigDecimal("10.00"), null, null, 2).hasNext());

        // 3) Kill pageSize+1 and encodeCursor mutants
        Expense e1 = mockExpense(101L, ownerId, mainCat);
        Expense e2 = mockExpense(102L, ownerId, mainCat);
        Expense e3 = mockExpense(103L, ownerId, mainCat);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        when(expenseRepository.findCursorPageGlobal(isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), pageableCaptor.capture()))
                .thenReturn(List.of(e1, e2, e3));
        CursorPageResponse<ExpenseResponse> page = expenseService.list(ownerId, true, null, null, null, null, null, null, null, null, null, 2);
        assertEquals(3, pageableCaptor.getValue().getPageSize());
        assertTrue(page.hasNext());
        String decoded = new String(Base64.getUrlDecoder().decode(page.nextCursor()), StandardCharsets.UTF_8);
        assertEquals(today + "|102", decoded);

        // 4) Kill update return-value and lambda$update$1 / lambda$update$2 mutants
        Expense ruleExp = mock(Expense.class, invocation -> switch (invocation.getMethod().getName()) {
            case "getId" -> 50L;
            case "getOwner" -> assignedOwner;
            case "getDescription" -> "old";
            case "getAmount" -> new BigDecimal("10.00");
            case "getCurrency" -> "INR";
            case "getSpentOn" -> today;
            case "getCategory" -> mainCat;
            case "getSetBy" -> CategorySource.RULE;
            case "isApproved" -> false;
            default -> RETURNS_DEFAULTS.answer(invocation);
        });
        when(expenseRepository.findByIdWithCategory(50L)).thenReturn(Optional.of(ruleExp));
        clearInvocations(categorizationStrategy);
        when(categorizationStrategy.match(eq("meal"), anyList())).thenReturn(CategorizationResult.noMatch());
        ExpenseResponse updatedUser = expenseService.update(ownerId, 50L, new ExpenseRequest("meal", new BigDecimal("20.00"), today, null), false);
        assertNotNull(updatedUser);
        verify(categorizationStrategy).match("meal", List.of(subRule));
        verify(categorizationStrategy).match("meal", List.of(mainRule));

        ExpenseResponse updatedAdmin = expenseService.update(ownerId, 50L, new ExpenseRequest("ignored", new BigDecimal("20.00"), today, null), true);
        assertNotNull(updatedAdmin);
    }

    @Test
    void createAndUpdateCoverInactiveCategoryBranchesTest() {
        Category inactiveMain = mock(Category.class, inv -> switch (inv.getMethod().getName()) {
            case "getId" -> 90L;
            case "getName" -> "InactiveMain";
            case "getColor" -> "#000000";
            case "getParent" -> null;
            case "isActive" -> false;
            default -> RETURNS_DEFAULTS.answer(inv);
        });
        Category activeSubInactiveParent = mock(Category.class, inv -> switch (inv.getMethod().getName()) {
            case "getId" -> 91L;
            case "getName" -> "SubInactiveParent";
            case "getColor" -> "#111111";
            case "getParent" -> inactiveMain;
            case "isActive" -> true;
            default -> RETURNS_DEFAULTS.answer(inv);
        });
        Category activeSubActiveParent = mock(Category.class, inv -> switch (inv.getMethod().getName()) {
            case "getId" -> 92L;
            case "getName" -> "SubActiveParent";
            case "getColor" -> "#222222";
            case "getParent" -> category;
            case "isActive" -> true;
            default -> RETURNS_DEFAULTS.answer(inv);
        });

        // 1) create: USER with inactive assigned main category -> ConflictException
        User userInactiveAssigned = mock(User.class, inv -> switch (inv.getMethod().getName()) {
            case "getId" -> ownerId;
            case "getRole" -> Role.USER;
            case "getAssignedCategory" -> inactiveMain;
            default -> RETURNS_DEFAULTS.answer(inv);
        });
        when(userRepository.getReferenceById(ownerId)).thenReturn(userInactiveAssigned);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(userInactiveAssigned));
        assertThrows(ConflictException.class,
                () -> expenseService.create(ownerId, new ExpenseRequest("test", new BigDecimal("10.00"), today, null)));

        // 2) create: ADMIN with inactive explicit category / inactive parent -> BadRequestException
        User adminUser = mock(User.class, inv -> switch (inv.getMethod().getName()) {
            case "getId" -> ownerId;
            case "getRole" -> Role.ADMIN;
            case "getAssignedCategory" -> inactiveMain;
            default -> RETURNS_DEFAULTS.answer(inv);
        });
        when(userRepository.getReferenceById(ownerId)).thenReturn(adminUser);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(adminUser));
        when(categoryRepository.findById(90L)).thenReturn(Optional.of(inactiveMain));
        when(categoryRepository.findById(91L)).thenReturn(Optional.of(activeSubInactiveParent));
        when(categoryRepository.findById(92L)).thenReturn(Optional.of(activeSubActiveParent));

        assertThrows(BadRequestException.class,
                () -> expenseService.create(ownerId, new ExpenseRequest("test", new BigDecimal("10.00"), today, 90L)));
        assertThrows(BadRequestException.class,
                () -> expenseService.create(ownerId, new ExpenseRequest("test", new BigDecimal("10.00"), today, 91L)));

        // 3) create: active sub-category with active parent succeeds
        saveExpense();
        ExpenseResponse created = expenseService.create(ownerId, new ExpenseRequest("ok", new BigDecimal("10.00"), today, 92L));
        assertEquals(92L, created.categoryId());

        // 4) update: non-admin with inactive category / inactive parent / active sub-category
        Expense exp = mockExpense(70L, ownerId, category);
        when(expenseRepository.findByIdWithCategory(70L)).thenReturn(Optional.of(exp));
        assertThrows(BadRequestException.class,
                () -> expenseService.update(ownerId, 70L, new ExpenseRequest("u", new BigDecimal("10.00"), today, 90L), false));
        assertThrows(BadRequestException.class,
                () -> expenseService.update(ownerId, 70L, new ExpenseRequest("u", new BigDecimal("10.00"), today, 91L), false));
        ExpenseResponse updated = expenseService.update(ownerId, 70L, new ExpenseRequest("u", new BigDecimal("10.00"), today, 92L), false);
        assertNotNull(updated);
    }
}
