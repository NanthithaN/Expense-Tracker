package com.expensetracker.service;

import com.expensetracker.dto.CategoryDtos.CategoryRequest;
import com.expensetracker.dto.CategoryDtos.CategoryResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ForbiddenAccessException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.RuleRepository;
import com.expensetracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final RuleRepository ruleRepository;

    public CategoryService(
            CategoryRepository categoryRepository,
            UserRepository userRepository,
            ExpenseRepository expenseRepository,
            RuleRepository ruleRepository
    ) {
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
        this.ruleRepository = ruleRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(Long ownerId) {
        return categoryRepository.findByOwnerIdOrderByNameAsc(ownerId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listSubCategories(Long parentId) {
        return categoryRepository.findByParentIdOrderByNameAsc(parentId).stream()
                .filter(Category::isActive)
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CategoryResponse create(Long ownerId, CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByOwnerIdAndNameIgnoreCase(ownerId, name)) {
            throw new ConflictException("Category '" + name + "' already exists");
        }
        User owner = userRepository.getReferenceById(ownerId);
        Category category = new Category(owner, name, request.color());
        if (request.parentId() != null) {
            Category parent = findOwnedCategory(ownerId, request.parentId());
            category.setParent(parent);
        }
        Category saved = categoryRepository.save(category);
        return toResponse(saved);
    }

    @Transactional
    public CategoryResponse update(Long ownerId, Long id, CategoryRequest request) {
        Category category = findOwnedCategory(ownerId, id);
        String name = request.name().trim();
        if (categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(ownerId, name, id)) {
            throw new ConflictException("Category '" + name + "' already exists");
        }
        category.setName(name);
        category.setColor(request.color());
        if (request.parentId() != null) {
            if (request.parentId().equals(id)) {
                throw new BadRequestException("A category cannot be its own parent");
            }
            if (category.getParent() == null && userRepository.existsByAssignedCategoryId(id)) {
                throw new ConflictException(
                        "Cannot convert main category '" + category.getName() + "' into a sub-category because users are assigned to it"
                );
            }
            category.setParent(findOwnedCategory(ownerId, request.parentId()));
        } else {
            category.setParent(null);
        }
        return toResponse(categoryRepository.save(category));
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        Category category = findOwnedCategory(ownerId, id);
        if (expenseRepository.existsByCategoryIdAndApprovedTrue(id) || ruleRepository.existsByCategoryId(id)) {
            throw new ConflictException(
                    "Cannot permanently delete category because it is associated with an approved expense or rule. Deactivate it instead."
            );
        }
        if (expenseRepository.existsByCategoryId(id)) {
            throw new ConflictException(
                    "Category is in use by existing expenses. Deactivate it instead to preserve historical records."
            );
        }
        categoryRepository.delete(category);
    }

    @Transactional
    public CategoryResponse setActive(Long ownerId, Long id, boolean active) {
        Category category = findOwnedCategory(ownerId, id);
        category.setActive(active);
        return toResponse(categoryRepository.save(category));
    }

    @Transactional(readOnly = true)
    public Category getOwnedCategory(Long ownerId, Long id) {
        return findOwnedCategory(ownerId, id);
    }

    private Category findOwnedCategory(Long ownerId, Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        if (!category.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenAccessException("You do not have access to this category");
        }
        return category;
    }

    private CategoryResponse toResponse(Category c) {
        Category parent = c.getParent();
        return new CategoryResponse(
                c.getId(),
                c.getOwner().getId(),
                c.getName(),
                c.getColor(),
                parent != null ? parent.getId() : null,
                parent != null ? parent.getName() : null,
                c.isActive()
        );
    }
}
