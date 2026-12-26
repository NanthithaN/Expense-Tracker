package com.expensetracker.repository;

import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.SummaryJob;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SummaryJobRepository extends JpaRepository<SummaryJob, Long> {

    List<SummaryJob> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    @Query("SELECT j FROM SummaryJob j JOIN FETCH j.owner WHERE j.id = :id")
    Optional<SummaryJob> findByIdWithOwner(@Param("id") Long id);

    @Query("SELECT j FROM SummaryJob j JOIN FETCH j.owner ORDER BY j.createdAt DESC")
    List<SummaryJob> findAllWithOwnerOrderByCreatedAtDesc();

    @Query("SELECT j FROM SummaryJob j JOIN FETCH j.owner WHERE j.status = :status ORDER BY j.createdAt DESC")
    List<SummaryJob> findByStatusWithOwnerOrderByCreatedAtDesc(@Param("status") JobStatus status);

    @Query("""
            SELECT j.id FROM SummaryJob j
            WHERE (j.status = com.expensetracker.entity.JobStatus.QUEUED AND j.nextAttemptAt <= :now)
               OR (j.status = com.expensetracker.entity.JobStatus.PROCESSING AND j.lockedUntil IS NOT NULL AND j.lockedUntil < :now)
            ORDER BY j.nextAttemptAt ASC, j.id ASC
            """)
    List<Long> findEligibleJobIds(@Param("now") Instant now, Pageable pageable);

    /**
     * Atomically claims a job for processing to prevent multiple workers from processing
     * the same job simultaneously, and recovers expired PROCESSING leases.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE SummaryJob j
            SET j.status = com.expensetracker.entity.JobStatus.PROCESSING,
                j.lockedBy = :workerId,
                j.lockedUntil = :leaseUntil
            WHERE j.id = :id
              AND (
                    (j.status = com.expensetracker.entity.JobStatus.QUEUED AND j.nextAttemptAt <= :now)
                 OR (j.status = com.expensetracker.entity.JobStatus.PROCESSING AND j.lockedUntil IS NOT NULL AND j.lockedUntil < :now)
              )
            """)
    int claimJob(
            @Param("id") Long id,
            @Param("workerId") String workerId,
            @Param("now") Instant now,
            @Param("leaseUntil") Instant leaseUntil
    );
}
