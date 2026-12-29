package com.expensetracker.service;

import com.expensetracker.dto.ExpenseDtos.CursorPageResponse;
import com.expensetracker.dto.ExpenseDtos.ExpenseRequest;
import com.expensetracker.dto.ExpenseDtos.ExpenseResponse;
import com.expensetracker.entity.*;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ForbiddenAccessException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.RuleRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.strategy.CategorizationResult;
import com.expensetracker.strategy.CategorizationStrategy;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

@Service
public class ExpenseService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final String EXPENSE_NOT_FOUND = "Expense not found: ";

    private final ExpenseRepository expenseRepository;
    private final CategoryService categoryService;
    private final CategoryRepository categoryRepository;
    private final RuleRepository ruleRepository;
    private final UserRepository userRepository;
    private final CategorizationStrategy categorizationStrategy;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            CategoryService categoryService,
            CategoryRepository categoryRepository,
            RuleRepository ruleRepository,
            UserRepository userRepository,
            CategorizationStrategy categorizationStrategy
    ) {
        this.expenseRepository = expenseRepository;
        this.categoryService = categoryService;
        this.categoryRepository = categoryRepository;
        this.ruleRepository = ruleRepository;
        this.userRepository = userRepository;
        this.categorizationStrategy = categorizationStrategy;
    }

    @Transactional
    public ExpenseResponse create(Long ownerId, ExpenseRequest request) {
        BigDecimal normalizedAmount = normalizeAmount(request.amount());
        User owner = userRepository.getReferenceById(ownerId);
        User fullOwner = userRepository.findById(ownerId).orElse(owner);
        Category assigned = fullOwner.getAssignedCategory();
        if (fullOwner.getRole() != Role.ADMIN && assigned != null && !assigned.isActive()) {
            throw new ConflictException("Your assigned main category is inactive. Add Expense is disabled.");
        }

        Category category = null;
        CategorySource setBy;
        Rule matchedRule = null;

        if (request.categoryId() != null) {
            category = resolveAllowedCategory(ownerId, request.categoryId());
            if (!category.isActive() || (category.getParent() != null && !category.getParent().isActive())) {
                throw new BadRequestException("Cannot add an expense to an inactive category.");
            }
            setBy = CategorySource.USER;
        } else {
            List<Rule> activeRules = ruleRepository.findAllActiveWithCategory();
            if (assigned != null) {
                Long assignedId = assigned.getId();
                activeRules = activeRules.stream()
                        .filter(r -> r.getCategory().getId().equals(assignedId)
                                || (r.getCategory().getParent() != null
                                && r.getCategory().getParent().getId().equals(assignedId)))
                        .toList();
            }
            List<Rule> subCategoryRules = activeRules.stream()
                    .filter(r -> r.getCategory().getParent() != null)
                    .toList();
            List<Rule> mainCategoryRules = activeRules.stream()
                    .filter(r -> r.getCategory().getParent() == null)
                    .toList();

            // 1. Check sub-category keywords first, 2. then main category keywords
            CategorizationResult result = categorizationStrategy.match(request.description(), subCategoryRules);
            if (!result.matched()) {
                result = categorizationStrategy.match(request.description(), mainCategoryRules);
            }
            if (result.matched()) {
                category = result.category();
                matchedRule = result.matchedRule();
                setBy = CategorySource.RULE;
            } else {
                // Leave Uncategorized when no sub-category or main-category keyword matches
                category = null;
                setBy = CategorySource.USER;
            }
        }

        Expense expense = new Expense(owner, request.description().trim(), normalizedAmount, request.spentOn(), category, setBy, matchedRule);
        return toResponse(expenseRepository.save(expense));
    }

    @Transactional(readOnly = true)
    public CursorPageResponse<ExpenseResponse> list(
            Long ownerId,
            boolean isAdmin,
            LocalDate fromDate,
            LocalDate toDate,
            Long categoryId,
            String userName,
            Boolean approved,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String search,
            String cursor,
            Integer size
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("fromDate must be on or before toDate");
        }
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            throw new BadRequestException("minAmount must be less than or equal to maxAmount");
        }
        int pageSize = size == null ? DEFAULT_PAGE_SIZE : Math.clamp(size, 1, MAX_PAGE_SIZE);

        LocalDate cursorDate = null;
        Long cursorId = null;
        if (cursor != null && !cursor.isBlank()) {
            String[] parts = decodeCursor(cursor);
            cursorDate = LocalDate.parse(parts[0]);
            cursorId = Long.parseLong(parts[1]);
        }

        String normalizedUserName = (userName == null || userName.isBlank()) ? null : userName.trim();
        String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
        List<Expense> results = isAdmin
                ? expenseRepository.findCursorPageGlobal(
                        fromDate, toDate, categoryId, normalizedUserName, approved, minAmount, maxAmount, normalizedSearch, cursorDate, cursorId, PageRequest.of(0, pageSize + 1)
                )
                : expenseRepository.findCursorPage(
                        ownerId, fromDate, toDate, categoryId, minAmount, maxAmount, normalizedSearch, cursorDate, cursorId, PageRequest.of(0, pageSize + 1)
                );

        boolean hasNext = results.size() > pageSize;
        List<Expense> pageItems = hasNext ? results.subList(0, pageSize) : results;
        String nextCursor = null;
        if (hasNext && !pageItems.isEmpty()) {
            Expense last = pageItems.get(pageItems.size() - 1);
            nextCursor = encodeCursor(last.getSpentOn(), last.getId());
        }

        return new CursorPageResponse<>(
                pageItems.stream().map(this::toResponse).toList(),
                nextCursor,
                hasNext
        );
    }

    @Transactional(readOnly = true)
    public ExpenseResponse getById(Long ownerId, Long id, boolean isAdmin) {
        if (isAdmin) {
            Expense expense = expenseRepository.findByIdWithCategory(id)
                    .orElseThrow(() -> new ResourceNotFoundException(EXPENSE_NOT_FOUND + id));
            return toResponse(expense);
        }
        return toResponse(getOwnedExpense(ownerId, id));
    }

    @Transactional
    public ExpenseResponse update(Long ownerId, Long id, ExpenseRequest request, boolean isAdmin) {
        if (isAdmin) {
            Expense expense = expenseRepository.findByIdWithCategory(id)
                    .orElseThrow(() -> new ResourceNotFoundException(EXPENSE_NOT_FOUND + id));
            if (request.categoryId() != null) {
                Category category = categoryService.getOwnedCategory(ownerId, request.categoryId());
                expense.setCategory(category);
                expense.setSetBy(CategorySource.USER);
                expense.setRule(null);
            }
            return toResponse(expenseRepository.save(expense));
        }
        Expense expense = getOwnedExpense(ownerId, id);
        if (expense.isApproved()) {
            throw new ConflictException("Approved expenses cannot be edited");
        }
        expense.setDescription(request.description().trim());
        expense.setAmount(normalizeAmount(request.amount()));
        expense.setSpentOn(request.spentOn());

        if (request.categoryId() != null) {
            Category category = resolveAllowedCategory(ownerId, request.categoryId());
            if (!category.isActive() || (category.getParent() != null && !category.getParent().isActive())) {
                throw new BadRequestException("Cannot assign an expense to an inactive category.");
            }
            expense.setCategory(category);
            expense.setSetBy(CategorySource.USER);
            expense.setRule(null);
        } else if (expense.getSetBy() == CategorySource.USER && expense.getCategory() != null) {
            // A category chosen by hand is never changed by rules
        } else {
            List<Rule> activeRules = ruleRepository.findAllActiveWithCategory();
            List<Rule> subCategoryRules = activeRules.stream()
                    .filter(r -> r.getCategory().getParent() != null)
                    .toList();
            List<Rule> mainCategoryRules = activeRules.stream()
                    .filter(r -> r.getCategory().getParent() == null)
                    .toList();
            CategorizationResult result = categorizationStrategy.match(request.description(), subCategoryRules);
            if (!result.matched()) {
                result = categorizationStrategy.match(request.description(), mainCategoryRules);
            }
            if (result.matched()) {
                expense.setCategory(result.category());
                expense.setRule(result.matchedRule());
                expense.setSetBy(CategorySource.RULE);
            } else {
                expense.setCategory(null);
                expense.setRule(null);
                expense.setSetBy(CategorySource.USER);
            }
        }
        return toResponse(expenseRepository.save(expense));
    }

    @Transactional
    public void delete(Long ownerId, Long id, boolean isAdmin) {
        if (isAdmin) {
            Expense expense = expenseRepository.findByIdWithCategory(id)
                    .orElseThrow(() -> new ResourceNotFoundException(EXPENSE_NOT_FOUND + id));
            expenseRepository.delete(expense);
            return;
        }
        Expense expense = getOwnedExpense(ownerId, id);
        if (expense.isApproved()) {
            throw new ConflictException("Approved expenses cannot be deleted");
        }
        expenseRepository.delete(expense);
    }

    @Transactional
    public ExpenseResponse setApproved(Long id, boolean approved) {
        Expense expense = expenseRepository.findByIdWithCategory(id)
                .orElseThrow(() -> new ResourceNotFoundException(EXPENSE_NOT_FOUND + id));
        expense.setApproved(approved);
        return toResponse(expenseRepository.save(expense));
    }

    private Category resolveAllowedCategory(Long ownerId, Long categoryId) {
        Category cat = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
        User user = userRepository.findById(ownerId).orElse(null);
        if (user != null && user.getRole() == Role.ADMIN) {
            return cat;
        }
        if (user != null && user.getAssignedCategory() != null) {
            Long assignedId = user.getAssignedCategory().getId();
            boolean isAssignedOrSub = cat.getId().equals(assignedId)
                    || (cat.getParent() != null && cat.getParent().getId().equals(assignedId));
            if (isAssignedOrSub) {
                return cat;
            }
        }
        if (cat.getOwner().getId().equals(ownerId)) {
            return cat;
        }
        throw new ForbiddenAccessException("You can only select your assigned category or its sub-categories");
    }

    private Expense getOwnedExpense(Long ownerId, Long id) {
        Expense expense = expenseRepository.findByIdWithCategory(id)
                .orElseThrow(() -> new ResourceNotFoundException(EXPENSE_NOT_FOUND + id));
        if (!expense.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenAccessException("You do not have access to this expense");
        }
        return expense;
    }

    private BigDecimal normalizeAmount(BigDecimal amount) {
        if (amount == null) {
            throw new BadRequestException("Amount is required");
        }
        if (amount.scale() > 2) {
            throw new BadRequestException("Amount must have at most 2 decimal places");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Amount must be greater than zero");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    private String encodeCursor(LocalDate spentOn, Long id) {
        String raw = spentOn + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private String[] decodeCursor(String cursor) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|");
            if (parts.length != 2) {
                throw new BadRequestException("Invalid pagination cursor");
            }
            return parts;
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid pagination cursor");
        }
    }

    private ExpenseResponse toResponse(Expense e) {
        return new ExpenseResponse(
                e.getId(),
                e.getOwner().getId(),
                e.getDescription(),
                e.getAmount().setScale(2, RoundingMode.HALF_UP),
                e.getCurrency(),
                e.getSpentOn(),
                e.getCategory() != null ? e.getCategory().getId() : null,
                e.getCategory() != null ? e.getCategory().getName() : null,
                e.getCategory() != null ? e.getCategory().getColor() : null,
                e.getSetBy(),
                e.getRule() != null ? e.getRule().getId() : null,
                e.isApproved(),
                e.getCreatedAt()
        );
    }
}
