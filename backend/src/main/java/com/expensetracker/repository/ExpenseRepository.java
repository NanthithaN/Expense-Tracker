package com.expensetracker.repository;

import com.expensetracker.entity.Expense;
import com.expensetracker.repository.projection.CategorySpendProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    @Query("""
            SELECT e FROM Expense e
            LEFT JOIN FETCH e.category
            WHERE e.id = :id
            """)
    Optional<Expense> findByIdWithCategory(@Param("id") Long id);

    @Query("""
            SELECT e FROM Expense e
            LEFT JOIN FETCH e.category
            WHERE e.owner.id = :ownerId
              AND (CAST(:fromDate AS LocalDate) IS NULL OR e.spentOn >= :fromDate)
              AND (CAST(:toDate AS LocalDate) IS NULL OR e.spentOn <= :toDate)
              AND (:categoryId IS NULL OR e.category.id = :categoryId OR e.category.parent.id = :categoryId)
              AND (:minAmount IS NULL OR e.amount >= :minAmount)
              AND (:maxAmount IS NULL OR e.amount <= :maxAmount)
              AND (CAST(:search AS String) IS NULL OR LOWER(e.description) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
              AND (CAST(:cursorDate AS LocalDate) IS NULL OR e.spentOn < :cursorDate OR (e.spentOn = :cursorDate AND e.id < :cursorId))
            ORDER BY e.spentOn DESC, e.id DESC
            """)
    List<Expense> findCursorPage(
            @Param("ownerId") Long ownerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("categoryId") Long categoryId,
            @Param("minAmount") BigDecimal minAmount,
            @Param("maxAmount") BigDecimal maxAmount,
            @Param("search") String search,
            @Param("cursorDate") LocalDate cursorDate,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM Expense e
            WHERE e.owner.id = :ownerId
              AND e.spentOn BETWEEN :fromDate AND :toDate
            """)
    BigDecimal sumAmountByOwnerAndPeriod(
            @Param("ownerId") Long ownerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT COUNT(e)
            FROM Expense e
            WHERE e.owner.id = :ownerId
              AND e.spentOn BETWEEN :fromDate AND :toDate
            """)
    long countByOwnerAndPeriod(
            @Param("ownerId") Long ownerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT c.id AS categoryId,
                   COALESCE(c.name, 'Uncategorized') AS categoryName,
                   COALESCE(c.color, '#94A3B8') AS categoryColor,
                   SUM(e.amount) AS totalAmount,
                   COUNT(e) AS expenseCount
            FROM Expense e
            LEFT JOIN e.category c
            WHERE e.owner.id = :ownerId
              AND e.spentOn BETWEEN :fromDate AND :toDate
            GROUP BY c.id, c.name, c.color
            ORDER BY SUM(e.amount) DESC
            """)
    List<CategorySpendProjection> aggregateByCategory(
            @Param("ownerId") Long ownerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT e FROM Expense e
            LEFT JOIN FETCH e.category
            WHERE e.owner.id = :ownerId
              AND e.spentOn BETWEEN :fromDate AND :toDate
            ORDER BY e.amount DESC, e.id DESC
            """)
    List<Expense> findTopExpenses(
            @Param("ownerId") Long ownerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @Query("""
            SELECT e FROM Expense e
            LEFT JOIN FETCH e.category
            JOIN FETCH e.owner
            WHERE (CAST(:fromDate AS LocalDate) IS NULL OR e.spentOn >= :fromDate)
              AND (CAST(:toDate AS LocalDate) IS NULL OR e.spentOn <= :toDate)
              AND (:categoryId IS NULL OR e.category.id = :categoryId OR e.category.parent.id = :categoryId)
              AND (CAST(:userName AS String) IS NULL OR LOWER(e.owner.name) LIKE LOWER(CONCAT('%', CAST(:userName AS String), '%')))
              AND (:approved IS NULL OR e.approved = :approved)
              AND (:minAmount IS NULL OR e.amount >= :minAmount)
              AND (:maxAmount IS NULL OR e.amount <= :maxAmount)
              AND (CAST(:search AS String) IS NULL OR LOWER(e.description) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
              AND (CAST(:cursorDate AS LocalDate) IS NULL OR e.spentOn < :cursorDate OR (e.spentOn = :cursorDate AND e.id < :cursorId))
            ORDER BY e.spentOn DESC, e.id DESC
            """)
    List<Expense> findCursorPageGlobal(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("categoryId") Long categoryId,
            @Param("userName") String userName,
            @Param("approved") Boolean approved,
            @Param("minAmount") BigDecimal minAmount,
            @Param("maxAmount") BigDecimal maxAmount,
            @Param("search") String search,
            @Param("cursorDate") LocalDate cursorDate,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );

    boolean existsByCategoryId(Long categoryId);
    boolean existsByCategoryIdAndApprovedTrue(Long categoryId);

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM Expense e
            WHERE e.approved = true
              AND e.spentOn BETWEEN :fromDate AND :toDate
            """)
    BigDecimal sumAmountByPeriod(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT COUNT(e)
            FROM Expense e
            WHERE e.approved = true
              AND e.spentOn BETWEEN :fromDate AND :toDate
            """)
    long countByPeriod(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT MIN(COALESCE(p.id, c.id)) AS categoryId,
                   COALESCE(p.name, c.name, 'Uncategorized') AS categoryName,
                   COALESCE(MIN(p.color), MIN(c.color), '#94A3B8') AS categoryColor,
                   SUM(e.amount) AS totalAmount,
                   COUNT(e) AS expenseCount
            FROM Expense e
            LEFT JOIN e.category c
            LEFT JOIN c.parent p
            WHERE e.approved = true
              AND e.spentOn BETWEEN :fromDate AND :toDate
              AND (c IS NULL OR (c.active = true AND (p IS NULL OR p.active = true)))
            GROUP BY COALESCE(p.name, c.name, 'Uncategorized')
            ORDER BY SUM(e.amount) DESC
            """)
    List<CategorySpendProjection> aggregateByCategoryGlobal(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM Expense e
            LEFT JOIN e.category c
            WHERE (c.id = :categoryId OR c.parent.id = :categoryId)
              AND e.spentOn BETWEEN :fromDate AND :toDate
            """)
    BigDecimal sumAmountByCategoryAndPeriod(
            @Param("categoryId") Long categoryId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT COUNT(e)
            FROM Expense e
            LEFT JOIN e.category c
            WHERE (c.id = :categoryId OR c.parent.id = :categoryId)
              AND e.spentOn BETWEEN :fromDate AND :toDate
            """)
    long countByCategoryAndPeriod(
            @Param("categoryId") Long categoryId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT MIN(c.id) AS categoryId,
                   COALESCE(c.name, 'Uncategorized') AS categoryName,
                   COALESCE(MIN(c.color), '#94A3B8') AS categoryColor,
                   SUM(e.amount) AS totalAmount,
                   COUNT(e) AS expenseCount
            FROM Expense e
            LEFT JOIN e.category c
            WHERE (c.id = :categoryId OR (c.parent.id = :categoryId AND c.active = true))
              AND e.spentOn BETWEEN :fromDate AND :toDate
            GROUP BY COALESCE(c.name, 'Uncategorized')
            ORDER BY SUM(e.amount) DESC
            """)
    List<CategorySpendProjection> aggregateBySingleCategory(
            @Param("categoryId") Long categoryId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT e FROM Expense e
            LEFT JOIN FETCH e.category c
            WHERE (c.id = :categoryId OR c.parent.id = :categoryId)
              AND e.spentOn BETWEEN :fromDate AND :toDate
            ORDER BY e.amount DESC, e.id DESC
            """)
    List<Expense> findTopExpensesByCategory(
            @Param("categoryId") Long categoryId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @Query("""
            SELECT e FROM Expense e
            LEFT JOIN FETCH e.category
            WHERE e.approved = true
              AND e.spentOn BETWEEN :fromDate AND :toDate
            ORDER BY e.amount DESC, e.id DESC
            """)
    List<Expense> findTopExpensesGlobal(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );
}
