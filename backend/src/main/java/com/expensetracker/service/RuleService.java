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
        if (ruleRepository.existsByCategoryId(category.getId())) {
            throw new ConflictException("A rule already exists for '" + category.getName() + "'. Edit the existing rule instead.");
        }
        User owner = userRepository.getReferenceById(ownerId);
        boolean active = request.active() == null || request.active();
        Rule saved = ruleRepository.save(new Rule(owner, request.keyword().trim(), category, active));
        return toResponse(saved);
    }

    @Transactional
    public RuleResponse update(Long ownerId, Long id, RuleRequest request) {
        Rule rule = getOwnedRule(ownerId, id);
        Category category = categoryService.getOwnedCategory(ownerId, request.categoryId());
        if (ruleRepository.existsByCategoryIdAndIdNot(category.getId(), id)) {
            throw new ConflictException("A rule already exists for '" + category.getName() + "'. Edit the existing rule instead.");
        }
        rule.setKeyword(request.keyword().trim());
        rule.setCategory(category);
        if (request.active() != null) {
            rule.setActive(request.active());
        }
        return toResponse(ruleRepository.save(rule));
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        Rule rule = getOwnedRule(ownerId, id);
        ruleRepository.delete(rule);
    }

    @Transactional(readOnly = true)
    public RuleTestResponse testRule(Long ownerId, RuleTestRequest request) {
        if (request.keyword() != null && !request.keyword().isBlank()) {
            String desc = request.description().toLowerCase(Locale.ROOT);
            String kw = request.keyword().trim().toLowerCase(Locale.ROOT);
            boolean matched = desc.contains(kw);
            return new RuleTestResponse(matched, null, matched ? request.keyword().trim() : null, null, null);
        }
        List<Rule> activeRules = ruleRepository.findAllActiveWithCategory();
        List<Rule> subCategoryRules = activeRules.stream()
                .filter(r -> r.getCategory().getParent() != null)
                .toList();
        List<Rule> mainCategoryRules = activeRules.stream()
                .filter(r -> r.getCategory().getParent() == null)
                .toList();
        // Match sub-category rules first, then main-category rules
        CategorizationResult result = categorizationStrategy.match(request.description(), subCategoryRules);
        if (!result.matched()) {
            result = categorizationStrategy.match(request.description(), mainCategoryRules);
        }
        if (!result.matched()) {
            return new RuleTestResponse(false, null, null, null, null);
        }
        return new RuleTestResponse(
                true,
                result.matchedRule().getId(),
                result.matchedRule().getKeyword(),
                result.category().getId(),
                result.category().getName()
        );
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
        return new RuleResponse(
                r.getId(),
                r.getOwner().getId(),
                r.getKeyword(),
                r.getCategory().getId(),
                r.getCategory().getName(),
                r.isActive()
        );
    }
}
