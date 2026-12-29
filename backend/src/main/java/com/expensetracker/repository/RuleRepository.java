package com.expensetracker.repository;

import com.expensetracker.entity.Rule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RuleRepository extends JpaRepository<Rule, Long> {

    @Query("SELECT r FROM Rule r JOIN FETCH r.category WHERE r.owner.id = :ownerId ORDER BY r.id ASC")
    List<Rule> findByOwnerIdWithCategory(@Param("ownerId") Long ownerId);

    @Query("SELECT r FROM Rule r JOIN FETCH r.category c LEFT JOIN c.parent p WHERE r.owner.id = :ownerId AND r.active = true AND c.active = true AND (p IS NULL OR p.active = true) ORDER BY r.id ASC")
    List<Rule> findActiveByOwnerIdWithCategory(@Param("ownerId") Long ownerId);

    @Query("SELECT r FROM Rule r JOIN FETCH r.category c LEFT JOIN c.parent p WHERE r.active = true AND c.active = true AND (p IS NULL OR p.active = true) ORDER BY r.id ASC")
    List<Rule> findAllActiveWithCategory();

    @Query("SELECT r FROM Rule r JOIN FETCH r.category WHERE r.id = :id")
    Optional<Rule> findByIdWithCategory(@Param("id") Long id);

    boolean existsByCategoryId(Long categoryId);
    boolean existsByCategoryIdAndIdNot(Long categoryId, Long id);
}
