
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private RuleRepository ruleRepository;

    @Mock
    private Category category;

    @Mock
    private User owner;

    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryService(
                categoryRepository,
                userRepository,
                expenseRepository,
                ruleRepository
        );
    }

    private void prepareOwnedCategory(Category cat, Long ownerId) {
        User categoryOwner = mock(User.class);

        when(cat.getOwner()).thenReturn(categoryOwner);
        when(categoryOwner.getId()).thenReturn(ownerId);
    }

    private void prepareResponseCategory(Category cat, Long id) {
        User categoryOwner = mock(User.class);

        when(cat.getId()).thenReturn(id);
        when(cat.getOwner()).thenReturn(categoryOwner);
        when(categoryOwner.getId()).thenReturn(100L);
        when(cat.getName()).thenReturn("Food");
        when(cat.getColor()).thenReturn("#FF0000");
        when(cat.getParent()).thenReturn(null);
    }

    private CategoryRequest request(String name, String color, Long parentId) {
        return new CategoryRequest(name, color, parentId);
    }

    // 1. List categories
    @Test
    void listCategoriesTest() {
        prepareResponseCategory(category, 1L);

        when(categoryRepository.findByOwnerIdOrderByNameAsc(100L))
                .thenReturn(List.of(category));

        List<CategoryResponse> result = categoryService.list(100L);

        assertNotNull(result);
        assertEquals(1, result.size());

        verify(categoryRepository)
                .findByOwnerIdOrderByNameAsc(100L);
    }

    // 2. List categories when none exist
    @Test
    void listCategoriesEmptyTest() {
        when(categoryRepository.findByOwnerIdOrderByNameAsc(100L))
                .thenReturn(List.of());

        List<CategoryResponse> result = categoryService.list(100L);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // 3. List subcategories
    @Test
    void listSubCategoriesTest() {
        prepareResponseCategory(category, 2L);
        when(category.isActive()).thenReturn(true);

        when(categoryRepository.findByParentIdOrderByNameAsc(1L))
                .thenReturn(List.of(category));

        List<CategoryResponse> result =
                categoryService.listSubCategories(1L);

        assertNotNull(result);
        assertEquals(1, result.size());

        verify(categoryRepository)
                .findByParentIdOrderByNameAsc(1L);
    }

    // 4. List subcategories when none exist
    @Test
    void listSubCategoriesEmptyTest() {
        when(categoryRepository.findByParentIdOrderByNameAsc(1L))
                .thenReturn(List.of());

        List<CategoryResponse> result =
                categoryService.listSubCategories(1L);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // 5. Create category successfully without a parent
    @Test
    void createCategoryTest() {
        Category savedCategory = mock(Category.class);

        when(categoryRepository.existsByOwnerIdAndNameIgnoreCase(100L, "Food"))
                .thenReturn(false);

        when(userRepository.getReferenceById(100L))
                .thenReturn(owner);

        when(categoryRepository.save(any(Category.class)))
                .thenReturn(savedCategory);

        prepareResponseCategory(savedCategory, 1L);

        CategoryResponse result = categoryService.create(
                100L,
                request(" Food ", "#FF0000", null)
        );

        assertNotNull(result);

        ArgumentCaptor<Category> captor =
                ArgumentCaptor.forClass(Category.class);

        verify(categoryRepository).save(captor.capture());

        Category createdCategory = captor.getValue();

        assertEquals("Food", createdCategory.getName());
        assertNull(createdCategory.getParent());

        verify(categoryRepository)
                .existsByOwnerIdAndNameIgnoreCase(100L, "Food");

        verify(userRepository).getReferenceById(100L);
    }

    // 6. Reject creation when category name already exists
    @Test
    void createDuplicateCategoryTest() {
        when(categoryRepository.existsByOwnerIdAndNameIgnoreCase(100L, "Food"))
                .thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> categoryService.create(
                        100L,
                        request(" Food ", "#FF0000", null)
                )
        );

        verify(categoryRepository, never()).save(any(Category.class));
        verify(userRepository, never()).getReferenceById(anyLong());
    }

    // 7. Create a subcategory with a valid parent
    @Test
    void createSubCategoryTest() {
        Category parent = mock(Category.class);
        Category savedCategory = mock(Category.class);

        when(categoryRepository.existsByOwnerIdAndNameIgnoreCase(100L, "Breakfast"))
                .thenReturn(false);

        when(userRepository.getReferenceById(100L))
                .thenReturn(owner);

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(parent));

        prepareOwnedCategory(parent, 100L);

        when(categoryRepository.save(any(Category.class)))
                .thenReturn(savedCategory);

        prepareResponseCategory(savedCategory, 2L);

        CategoryResponse result = categoryService.create(
                100L,
                request("Breakfast", "#00FF00", 1L)
        );

        assertNotNull(result);

        ArgumentCaptor<Category> captor =
                ArgumentCaptor.forClass(Category.class);

        verify(categoryRepository).save(captor.capture());

        assertSame(parent, captor.getValue().getParent());
        verify(categoryRepository).findById(1L);
    }

    // 8. Create subcategory with a non-existing parent
    @Test
    void createSubCategoryParentNotFoundTest() {
        when(categoryRepository.existsByOwnerIdAndNameIgnoreCase(100L, "Breakfast"))
                .thenReturn(false);

        when(userRepository.getReferenceById(100L))
                .thenReturn(owner);

        when(categoryRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> categoryService.create(
                        100L,
                        request("Breakfast", "#00FF00", 99L)
                )
        );

        verify(categoryRepository, never()).save(any(Category.class));
    }

    // 9. Update category successfully without a parent
    @Test
    void updateCategoryTest() {
        prepareOwnedCategory(category, 100L);

        when(category.getParent()).thenReturn(null);
        when(category.getName()).thenReturn("Updated Food");
        when(category.getColor()).thenReturn("#0000FF");

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(
                100L, "Updated Food", 1L
        )).thenReturn(false);

        when(categoryRepository.save(category)).thenReturn(category);

        CategoryResponse result = categoryService.update(
                100L,
                1L,
                request(" Updated Food ", "#0000FF", null)
        );

        assertNotNull(result);

        verify(category).setName("Updated Food");
        verify(category).setColor("#0000FF");
        verify(category).setParent(null);
        verify(categoryRepository).save(category);
    }

    // 10. Reject update when another category has the same name
    @Test
    void updateDuplicateCategoryTest() {
        prepareOwnedCategory(category, 100L);

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(
                100L, "Food", 1L
        )).thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> categoryService.update(
                        100L,
                        1L,
                        request("Food", "#FF0000", null)
                )
        );

        verify(categoryRepository, never()).save(any(Category.class));
    }

    // 11. Reject category as its own parent
    @Test
    void updateCategoryWithItselfAsParentTest() {
        prepareOwnedCategory(category, 100L);

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(
                100L, "Food", 1L
        )).thenReturn(false);

        assertThrows(
                BadRequestException.class,
                () -> categoryService.update(
                        100L,
                        1L,
                        request("Food", "#FF0000", 1L)
                )
        );

        verify(categoryRepository, never()).save(any(Category.class));
    }

    // 12. Reject converting an assigned main category into a subcategory
    @Test
    void updateAssignedMainCategoryTest() {
        prepareOwnedCategory(category, 100L);

        when(category.getParent()).thenReturn(null);
        when(category.getName()).thenReturn("Food");

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(
                100L, "Food", 1L
        )).thenReturn(false);

        when(userRepository.existsByAssignedCategoryId(1L))
                .thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> categoryService.update(
                        100L,
                        1L,
                        request("Food", "#FF0000", 2L)
                )
        );

        verify(categoryRepository, never()).save(any(Category.class));
    }

    // 13. Update category with a valid parent
    @Test
    void updateCategoryWithParentTest() {
        Category parent = mock(Category.class);

        prepareOwnedCategory(category, 100L);
        prepareOwnedCategory(parent, 100L);

        when(category.getParent()).thenReturn(null, parent);
        when(category.getName()).thenReturn("Breakfast");
        when(category.getColor()).thenReturn("#00FF00");

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(
                100L, "Breakfast", 1L
        )).thenReturn(false);

        when(userRepository.existsByAssignedCategoryId(1L))
                .thenReturn(false);

        when(categoryRepository.findById(2L))
                .thenReturn(Optional.of(parent));

        when(categoryRepository.save(category)).thenReturn(category);

        CategoryResponse result = categoryService.update(
                100L,
                1L,
                request("Breakfast", "#00FF00", 2L)
        );

        assertNotNull(result);

        verify(category).setParent(parent);
        verify(categoryRepository).save(category);
    }

    // 14. Reject update when requested parent does not exist
    @Test
    void updateCategoryWithMissingParentTest() {
        prepareOwnedCategory(category, 100L);

        when(category.getParent()).thenReturn(null);

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(
                100L, "Food", 1L
        )).thenReturn(false);

        when(userRepository.existsByAssignedCategoryId(1L))
                .thenReturn(false);

        when(categoryRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> categoryService.update(
                        100L,
                        1L,
                        request("Food", "#FF0000", 99L)
                )
        );

        verify(categoryRepository, never()).save(any(Category.class));
    }

    // 15. Delete category successfully
    @Test
    void deleteCategoryTest() {
        prepareOwnedCategory(category, 100L);

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(expenseRepository.existsByCategoryId(1L))
                .thenReturn(false);

        when(ruleRepository.existsByCategoryId(1L))
                .thenReturn(false);

        categoryService.delete(100L, 1L);

        verify(categoryRepository).delete(category);
    }

    // 16. Reject deletion when category is used by an expense
    @Test
    void deleteCategoryUsedByExpenseTest() {
        prepareOwnedCategory(category, 100L);

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(expenseRepository.existsByCategoryIdAndApprovedTrue(1L))
                .thenReturn(false);
        when(ruleRepository.existsByCategoryId(1L))
                .thenReturn(false);
        when(expenseRepository.existsByCategoryId(1L))
                .thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> categoryService.delete(100L, 1L)
        );

        verify(categoryRepository, never()).delete(any(Category.class));
    }

    // 17. Reject deletion when category is used by a rule
    @Test
    void deleteCategoryUsedByRuleTest() {
        prepareOwnedCategory(category, 100L);

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(expenseRepository.existsByCategoryIdAndApprovedTrue(1L))
                .thenReturn(false);

        when(ruleRepository.existsByCategoryId(1L))
                .thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> categoryService.delete(100L, 1L)
        );

        verify(categoryRepository, never()).delete(any(Category.class));
    }

    // 18. Get an owned category successfully
    @Test
    void getOwnedCategorySuccessTest() {
        prepareOwnedCategory(category, 100L);

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        Category result = categoryService.getOwnedCategory(100L, 1L);

        assertSame(category, result);
    }

    // 19. Get a category that does not exist
    @Test
    void getOwnedCategoryNotFoundTest() {
        when(categoryRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> categoryService.getOwnedCategory(100L, 99L)
        );
    }

    // 20. Reject access to another user's category
    @Test
    void getOwnedCategoryForbiddenTest() {
        prepareOwnedCategory(category, 200L);

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        assertThrows(
                ForbiddenAccessException.class,
                () -> categoryService.getOwnedCategory(100L, 1L)
        );
    }
}
