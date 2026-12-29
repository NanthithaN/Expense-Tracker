package com.expensetracker.service;

import com.expensetracker.dto.RuleDtos.RuleRequest;
import com.expensetracker.dto.RuleDtos.RuleResponse;
import com.expensetracker.dto.RuleDtos.RuleTestRequest;
import com.expensetracker.dto.RuleDtos.RuleTestResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Rule;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ForbiddenAccessException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.RuleRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.strategy.CategorizationResult;
import com.expensetracker.strategy.CategorizationStrategy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class RuleService {

    private final RuleRepository ruleRepository;
    private final CategoryService categoryService;
    private final UserRepository userRepository;
    private final CategorizationStrategy categorizationStrategy;

    public RuleService(
            RuleRepository ruleRepository,
            CategoryService categoryService,
            UserRepository userRepository,
            CategorizationStrategy categorizationStrategy
    ) {
        this.ruleRepository = ruleRepository;
        this.categoryService = categoryService;
        this.userRepository = userRepository;
        this.categorizationStrategy = categorizationStrategy;
    }

    @Transactional(readOnly = true)
    public List<RuleResponse> list(Long ownerId) {
        return ruleRepository.findByOwnerIdWithCategory(ownerId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RuleResponse create(Long ownerId, RuleRequest request) {
        Category category = categoryService.getOwnedCategory(ownerId, request.categoryId());
        if (!category.isActive() || (category.getParent() != null && !category.getParent().isActive())) {
            throw new BadRequestException("Cannot configure a rule for an inactive category.");
        }
        if (ruleRepository.existsByCategoryId(category.getId())) {
            throw new ConflictException("A rule already exists for '" + category.getName() + "'. Edit the existing rule instead.");
        }
        User owner = userRepository.getReferenceById(ownerId);
        boolean active = request.active() == null || request.active();
        String kw = request.keyword() == null ? "" : request.keyword().trim();
        Rule saved = ruleRepository.save(new Rule(owner, kw, category, active));
        return toResponse(saved);
    }

    @Transactional
    public RuleResponse update(Long ownerId, Long id, RuleRequest request) {
        Rule rule = getOwnedRule(ownerId, id);
        Category category = categoryService.getOwnedCategory(ownerId, request.categoryId());
        if (!category.isActive() || (category.getParent() != null && !category.getParent().isActive())) {
            throw new BadRequestException("Cannot configure a rule for an inactive category.");
        }
        if (ruleRepository.existsByCategoryIdAndIdNot(category.getId(), id)) {
            throw new ConflictException("A rule already exists for '" + category.getName() + "'. Edit the existing rule instead.");
        }
        rule.setKeyword(request.keyword() == null ? "" : request.keyword().trim());
        rule.setCategory(category);
        if (request.active() != null) {
            rule.setActive(request.active());
        }
        return toResponse(ruleRepository.save(rule));
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        Rule rule = getOwnedRule(ownerId, id);
        Category category = rule.getCategory();
        if (!category.isActive() || (category.getParent() != null && !category.getParent().isActive())) {
            throw new ConflictException("Cannot delete a rule for a deactivated category or sub-category.");
        }
        ruleRepository.delete(rule);
    }

    @Transactional(readOnly = true)
    public RuleTestResponse testRule(Long ownerId, RuleTestRequest request) {
        String desc = request.description().toLowerCase(Locale.ROOT);
        List<Rule> candidateRules = filterRulesByOptionalKeyword(
                ruleRepository.findAllActiveWithCategory(),
                request.keyword()
        );
        List<Rule> subCategoryRules = candidateRules.stream()
                .filter(r -> r.getCategory().getParent() != null)
                .toList();
        List<Rule> mainCategoryRules = candidateRules.stream()
                .filter(r -> r.getCategory().getParent() == null)
                .toList();

        CategorizationResult subResult = categorizationStrategy.match(request.description(), subCategoryRules);
        CategorizationResult mainResult = categorizationStrategy.match(request.description(), mainCategoryRules);

        StringBuilder matchedKeywords = new StringBuilder();
        StringBuilder matchedCategories = new StringBuilder();
        collectOptionalMatches(desc, request.keyword(), matchedKeywords);

        Long ruleId = null;
        Long categoryId = null;

        if (subResult.matched()) {
            appendSubMatch(desc, subResult, matchedKeywords, matchedCategories);
            ruleId = subResult.matchedRule().getId();
            categoryId = subResult.category().getId();
        }
        if (mainResult.matched()) {
            appendMainMatch(desc, mainResult, matchedKeywords, matchedCategories);
            if (ruleId == null) {
                ruleId = mainResult.matchedRule().getId();
                categoryId = mainResult.category().getId();
            }
        }

        if (matchedKeywords.isEmpty() && matchedCategories.isEmpty()) {
            return new RuleTestResponse(false, null, null, null, null);
        }
        return new RuleTestResponse(
                true,
                ruleId,
                matchedKeywords.toString(),
                categoryId,
                matchedCategories.isEmpty() ? null : matchedCategories.toString()
        );
    }

    private List<Rule> filterRulesByOptionalKeyword(List<Rule> activeRules, String optionalKeyword) {
        if (optionalKeyword == null || optionalKeyword.isBlank()) {
            return activeRules;
        }
        String[] optKeywords = optionalKeyword.split(",");
        return activeRules.stream()
                .filter(r -> isRuleRelatedToKeywords(r, optKeywords))
                .toList();
    }

    private void collectOptionalMatches(String lowerDesc, String optionalKeyword, StringBuilder matchedKeywords) {
        if (optionalKeyword == null || optionalKeyword.isBlank()) {
            return;
        }
        for (String kw : optionalKeyword.split(",")) {
            String trimmed = kw.trim();
            if (!trimmed.isEmpty() && lowerDesc.contains(trimmed.toLowerCase(Locale.ROOT))) {
                appendUnique(matchedKeywords, trimmed);
            }
        }
    }

    private void appendSubMatch(String lowerDesc, CategorizationResult subResult,
                                StringBuilder matchedKeywords, StringBuilder matchedCategories) {
        appendUnique(matchedKeywords, findMatchingWord(lowerDesc, subResult.matchedRule().getKeyword()));
        appendUnique(matchedCategories, subResult.category().getName());
        if (subResult.category().getParent() != null) {
            appendUnique(matchedCategories, subResult.category().getParent().getName());
        }
    }

    private void appendMainMatch(String lowerDesc, CategorizationResult mainResult,
                                 StringBuilder matchedKeywords, StringBuilder matchedCategories) {
        appendUnique(matchedKeywords, findMatchingWord(lowerDesc, mainResult.matchedRule().getKeyword()));
        appendUnique(matchedCategories, mainResult.category().getName());
    }

    private boolean isRuleRelatedToKeywords(Rule rule, String[] optKeywords) {
        String catName = rule.getCategory().getName() != null ? rule.getCategory().getName().toLowerCase(Locale.ROOT) : "";
        String parentName = (rule.getCategory().getParent() != null && rule.getCategory().getParent().getName() != null)
                ? rule.getCategory().getParent().getName().toLowerCase(Locale.ROOT) : "";
        String ruleKw = rule.getKeyword() != null ? rule.getKeyword().toLowerCase(Locale.ROOT) : "";
        for (String raw : optKeywords) {
            String kw = raw.trim().toLowerCase(Locale.ROOT);
            if (!kw.isEmpty() && (catName.contains(kw) || parentName.contains(kw) || ruleKw.contains(kw))) {
                return true;
            }
        }
        return false;
    }

    private String findMatchingWord(String lowerDesc, String ruleKeywords) {
        if (ruleKeywords == null) {
            return "";
        }
        for (String kw : ruleKeywords.split(",")) {
            String trimmed = kw.trim();
            if (!trimmed.isEmpty() && lowerDesc.contains(trimmed.toLowerCase(Locale.ROOT))) {
                return trimmed;
            }
        }
        return ruleKeywords.trim();
    }

    private void appendUnique(StringBuilder sb, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        String current = sb.toString().toLowerCase(Locale.ROOT);
        for (String part : current.split(",")) {
            if (part.trim().equals(value.trim().toLowerCase(Locale.ROOT))) {
                return;
            }
        }
        if (!sb.isEmpty()) {
            sb.append(", ");
        }
        sb.append(value.trim());
    }

    private Rule getOwnedRule(Long ownerId, Long id) {
        Rule rule = ruleRepository.findByIdWithCategory(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found: " + id));
        if (!rule.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenAccessException("You do not have access to this rule");
        }
        return rule;
    }

    private RuleResponse toResponse(Rule r) {
        Category cat = r.getCategory();
        boolean effectiveActive = r.isActive()
                && cat.isActive()
                && (cat.getParent() == null || cat.getParent().isActive());
        return new RuleResponse(
                r.getId(),
                r.getOwner().getId(),
                r.getKeyword(),
                cat.getId(),
                cat.getName(),
                effectiveActive
        );
    }
}
