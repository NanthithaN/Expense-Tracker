
package com.expensetracker.repository;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CategoryRepositoryTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private EntityManager entityManager;

    private User owner;
    private User anotherOwner;

    @BeforeEach
    void setUp() {
        String uniqueId = UUID.randomUUID().toString();

        owner = new User(
                "Test User",
                "test-" + uniqueId + "@example.com",
                "password123",
                Role.USER
        );

        anotherOwner = new User(
                "Another User",
                "another-" + uniqueId + "@example.com",
                "password123",
                Role.USER
        );

        entityManager.persist(owner);
        entityManager.persist(anotherOwner);
        entityManager.flush();
    }

    @Test
    void findByOwnerIdOrderByNameAsc_shouldReturnCategoriesInAscendingOrder() {
        Category zCategory = new Category(owner, "Zebra", "#000000");
        Category aCategory = new Category(owner, "Apple", "#FFFFFF");
        Category mCategory = new Category(owner, "Medical", "#FF0000");

        entityManager.persist(zCategory);
        entityManager.persist(aCategory);
        entityManager.persist(mCategory);
        entityManager.flush();

        List<Category> result =
                categoryRepository.findByOwnerIdOrderByNameAsc(owner.getId());

        assertThat(result).hasSize(3);
        assertThat(result)
                .extracting(Category::getName)
                .containsExactly("Apple", "Medical", "Zebra");
    }

    @Test
    void findByOwnerIdOrderByNameAsc_shouldReturnEmptyListWhenOwnerHasNoCategories() {
        List<Category> result =
                categoryRepository.findByOwnerIdOrderByNameAsc(anotherOwner.getId());

        assertThat(result).isEmpty();
    }

    @Test
    void findByParentIdOrderByNameAsc_shouldReturnChildCategoriesInAscendingOrder() {
        Category parent = new Category(owner, "Food", "#123456");
        entityManager.persist(parent);
        entityManager.flush();

        Category zChild = new Category(owner, "Zebra Food", "#111111");
        zChild.setParent(parent);

        Category aChild = new Category(owner, "Apple Food", "#222222");
        aChild.setParent(parent);

        entityManager.persist(zChild);
        entityManager.persist(aChild);
        entityManager.flush();

        List<Category> result =
                categoryRepository.findByParentIdOrderByNameAsc(parent.getId());

        assertThat(result).hasSize(2);
        assertThat(result)
                .extracting(Category::getName)
                .containsExactly("Apple Food", "Zebra Food");
    }

    @Test
    void findByParentIdOrderByNameAsc_shouldReturnEmptyListWhenNoChildrenExist() {
        Category parent = new Category(owner, "Travel", "#123456");

        entityManager.persist(parent);
        entityManager.flush();

        List<Category> result =
                categoryRepository.findByParentIdOrderByNameAsc(parent.getId());

        assertThat(result).isEmpty();
    }

    @Test
    void findByIdAndOwnerId_shouldReturnCategoryWhenIdAndOwnerMatch() {
        Category category = new Category(owner, "Shopping", "#123456");

        entityManager.persist(category);
        entityManager.flush();

        Optional<Category> result =
                categoryRepository.findByIdAndOwnerId(
                        category.getId(),
                        owner.getId()
                );

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Shopping");
    }

    @Test
    void findByIdAndOwnerId_shouldReturnEmptyWhenOwnerDoesNotMatch() {
        Category category = new Category(owner, "Shopping", "#123456");

        entityManager.persist(category);
        entityManager.flush();

        Optional<Category> result =
                categoryRepository.findByIdAndOwnerId(
                        category.getId(),
                        anotherOwner.getId()
                );

        assertThat(result).isEmpty();
    }

    @Test
    void existsByOwnerIdAndNameIgnoreCase_shouldReturnTrueWhenNameMatchesIgnoringCase() {
        Category category = new Category(owner, "Food", "#123456");

        entityManager.persist(category);
        entityManager.flush();

        boolean result =
                categoryRepository.existsByOwnerIdAndNameIgnoreCase(
                        owner.getId(),
                        "FOOD"
                );

        assertThat(result).isTrue();
    }

    @Test
    void existsByOwnerIdAndNameIgnoreCase_shouldReturnFalseWhenNameDoesNotExist() {
        boolean result =
                categoryRepository.existsByOwnerIdAndNameIgnoreCase(
                        owner.getId(),
                        "Entertainment"
                );

        assertThat(result).isFalse();
    }

    @Test
    void existsByOwnerIdAndNameIgnoreCaseAndIdNot_shouldReturnTrueForAnotherMatchingCategory() {
        Category first = new Category(owner, "Food", "#123456");
        Category second = new Category(owner, "Travel", "#654321");

        entityManager.persist(first);
        entityManager.persist(second);
        entityManager.flush();

        boolean result =
                categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(
                        owner.getId(),
                        "FOOD",
                        second.getId()
                );

        assertThat(result).isTrue();
    }

    @Test
    void existsByOwnerIdAndNameIgnoreCaseAndIdNot_shouldReturnFalseWhenOnlyMatchingCategoryHasExcludedId() {
        Category category = new Category(owner, "Food", "#123456");

        entityManager.persist(category);
        entityManager.flush();

        boolean result =
                categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(
                        owner.getId(),
                        "FOOD",
                        category.getId()
                );

        assertThat(result).isFalse();
    }

    @Test
    void existsByOwnerIdAndNameIgnoreCaseAndIdNot_shouldReturnFalseForDifferentOwner() {
        Category category = new Category(owner, "Food", "#123456");

        entityManager.persist(category);
        entityManager.flush();

        boolean result =
                categoryRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(
                        anotherOwner.getId(),
                        "Food",
                        category.getId()
                );

        assertThat(result).isFalse();
    }
}
