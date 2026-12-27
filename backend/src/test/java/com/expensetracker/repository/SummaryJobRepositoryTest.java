
package com.expensetracker.repository;

import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class SummaryJobRepositoryTest {

    @Autowired
    private SummaryJobRepository summaryJobRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private User owner;
    private User anotherOwner;

    private final LocalDate today = LocalDate.of(2026, 12, 27);

    @BeforeEach
    void setUp() {

        owner = new User(
                "Test User",
                "test@example.com",
                "password",
                Role.USER
        );

        anotherOwner = new User(
                "Another User",
                "another@example.com",
                "password",
                Role.USER
        );

        entityManager.persist(owner);
        entityManager.persist(anotherOwner);

        entityManager.flush();
        entityManager.clear();
    }

    // --------------------------------------------------
    // FIND BY OWNER ID
    // --------------------------------------------------

    @Test
    void findByOwnerIdOrderByCreatedAtDescReturnsOwnersJobsTest() {

        createJob(owner);
        createJob(owner);
        createJob(anotherOwner);

        List<SummaryJob> result =
                summaryJobRepository.findByOwnerIdOrderByCreatedAtDesc(
                        owner.getId()
                );

        assertEquals(2, result.size());

        assertTrue(result.stream().allMatch(
                job -> job.getOwner().getId().equals(owner.getId())
        ));
    }

    @Test
    void findByOwnerIdOrderByCreatedAtDescReturnsEmptyWhenNoJobsExistTest() {

        List<SummaryJob> result =
                summaryJobRepository.findByOwnerIdOrderByCreatedAtDesc(
                        owner.getId()
                );

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // FIND BY ID WITH OWNER
    // --------------------------------------------------

    @Test
    void findByIdWithOwnerReturnsJobTest() {

        SummaryJob job = createJob(owner);

        Optional<SummaryJob> result =
                summaryJobRepository.findByIdWithOwner(job.getId());

        assertTrue(result.isPresent());
        assertEquals(job.getId(), result.get().getId());
        assertEquals(owner.getId(), result.get().getOwner().getId());
    }

    @Test
    void findByIdWithOwnerReturnsEmptyWhenNotFoundTest() {

        Optional<SummaryJob> result =
                summaryJobRepository.findByIdWithOwner(99999L);

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // FIND ALL WITH OWNER
    // --------------------------------------------------

    @Test
    void findAllWithOwnerOrderByCreatedAtDescReturnsAllJobsTest() {

        createJob(owner);
        createJob(anotherOwner);
        createJob(owner);

        List<SummaryJob> result =
                summaryJobRepository.findAllWithOwnerOrderByCreatedAtDesc();

        assertEquals(3, result.size());

        assertTrue(result.stream().allMatch(
                job -> job.getOwner() != null
        ));
    }

    @Test
    void findAllWithOwnerOrderByCreatedAtDescReturnsEmptyWhenNoJobsExistTest() {

        List<SummaryJob> result =
                summaryJobRepository.findAllWithOwnerOrderByCreatedAtDesc();

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // FIND BY STATUS WITH OWNER
    // --------------------------------------------------

    @Test
    void findByStatusWithOwnerOrderByCreatedAtDescReturnsMatchingJobsTest() {

        SummaryJob queued = createJob(owner);
        SummaryJob processing = createJob(owner);
        SummaryJob done = createJob(anotherOwner);

        processing.setStatus(JobStatus.PROCESSING);
        done.setStatus(JobStatus.DONE);

        entityManager.flush();
        entityManager.clear();

        List<SummaryJob> result =
                summaryJobRepository.findByStatusWithOwnerOrderByCreatedAtDesc(
                        JobStatus.QUEUED
                );

        assertEquals(1, result.size());
        assertEquals(queued.getId(), result.get(0).getId());
        assertEquals(JobStatus.QUEUED, result.get(0).getStatus());
        assertNotNull(result.get(0).getOwner());
    }

    @Test
    void findByStatusWithOwnerOrderByCreatedAtDescReturnsEmptyWhenNoMatchingJobsTest() {

        createJob(owner);

        List<SummaryJob> result =
                summaryJobRepository.findByStatusWithOwnerOrderByCreatedAtDesc(
                        JobStatus.DONE
                );

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // FIND ELIGIBLE JOB IDS
    // --------------------------------------------------

    @Test
    void findEligibleJobIdsReturnsQueuedJobsWhoseRetryTimeHasArrivedTest() {

        Instant now = Instant.now();

        SummaryJob eligibleJob = createJob(owner);
        eligibleJob.setNextAttemptAt(now.minusSeconds(60));

        SummaryJob futureJob = createJob(owner);
        futureJob.setNextAttemptAt(now.plusSeconds(600));

        entityManager.flush();
        entityManager.clear();

        List<Long> result =
                summaryJobRepository.findEligibleJobIds(
                        now,
                        org.springframework.data.domain.PageRequest.of(0, 10)
                );

        assertEquals(1, result.size());
        assertEquals(eligibleJob.getId(), result.get(0));
        assertFalse(result.contains(futureJob.getId()));
    }

    @Test
    void findEligibleJobIdsReturnsExpiredProcessingJobsTest() {

        Instant now = Instant.now();

        SummaryJob expiredJob = createJob(owner);
        expiredJob.setStatus(JobStatus.PROCESSING);
        expiredJob.setLockedUntil(now.minusSeconds(60));

        SummaryJob activeJob = createJob(owner);
        activeJob.setStatus(JobStatus.PROCESSING);
        activeJob.setLockedUntil(now.plusSeconds(600));

        entityManager.flush();
        entityManager.clear();

        List<Long> result =
                summaryJobRepository.findEligibleJobIds(
                        now,
                        org.springframework.data.domain.PageRequest.of(0, 10)
                );

        assertEquals(1, result.size());
        assertEquals(expiredJob.getId(), result.get(0));
    }

    @Test
    void findEligibleJobIdsExcludesProcessingJobsWithoutLockExpiryTest() {

        Instant now = Instant.now();

        SummaryJob job = createJob(owner);
        job.setStatus(JobStatus.PROCESSING);
        job.setLockedUntil(null);

        entityManager.flush();
        entityManager.clear();

        List<Long> result =
                summaryJobRepository.findEligibleJobIds(
                        now,
                        org.springframework.data.domain.PageRequest.of(0, 10)
                );

        assertFalse(result.contains(job.getId()));
    }

    @Test
    void findEligibleJobIdsExcludesCompletedAndFailedJobsTest() {

        Instant now = Instant.now();

        SummaryJob doneJob = createJob(owner);
        doneJob.setStatus(JobStatus.DONE);
        doneJob.setNextAttemptAt(now.minusSeconds(60));

        SummaryJob failedJob = createJob(owner);
        failedJob.setStatus(JobStatus.FAILED);
        failedJob.setNextAttemptAt(now.minusSeconds(60));

        entityManager.flush();
        entityManager.clear();

        List<Long> result =
                summaryJobRepository.findEligibleJobIds(
                        now,
                        org.springframework.data.domain.PageRequest.of(0, 10)
                );

        assertFalse(result.contains(doneJob.getId()));
        assertFalse(result.contains(failedJob.getId()));
    }

    @Test
    void findEligibleJobIdsRespectsPageSizeTest() {

        Instant now = Instant.now();

        SummaryJob first = createJob(owner);
        first.setNextAttemptAt(now.minusSeconds(300));

        SummaryJob second = createJob(owner);
        second.setNextAttemptAt(now.minusSeconds(200));

        SummaryJob third = createJob(owner);
        third.setNextAttemptAt(now.minusSeconds(100));

        entityManager.flush();
        entityManager.clear();

        List<Long> result =
                summaryJobRepository.findEligibleJobIds(
                        now,
                        org.springframework.data.domain.PageRequest.of(0, 2)
                );

        assertEquals(2, result.size());
        assertEquals(first.getId(), result.get(0));
        assertEquals(second.getId(), result.get(1));
    }

    // --------------------------------------------------
    // CLAIM JOB
    // --------------------------------------------------

    @Test
void claimJobSuccessfullyClaimsEligibleQueuedJobTest() {

    Instant now = Instant.now();

    SummaryJob job = createJob(owner);
    job.setNextAttemptAt(now.minusSeconds(60));

    entityManager.flush();

    int updated = summaryJobRepository.claimJob(
            job.getId(),
            "worker-1",
            now,
            now.plusSeconds(300)
    );

    assertEquals(1, updated);

    SummaryJob updatedJob = summaryJobRepository
            .findById(job.getId())
            .orElseThrow();

    assertEquals(JobStatus.PROCESSING, updatedJob.getStatus());
    assertEquals("worker-1", updatedJob.getLockedBy());

    assertTrue(
            Math.abs(
                    java.time.Duration.between(
                            now.plusSeconds(300),
                            updatedJob.getLockedUntil()
                    ).toNanos()
            ) <= 1000,
            "lockedUntil should be within 1 microsecond of the expected value"
    );
}

    @Test
    void claimJobSuccessfullyReclaimsExpiredProcessingJobTest() {

        Instant now = Instant.now();

        SummaryJob job = createJob(owner);
        job.setStatus(JobStatus.PROCESSING);
        job.setLockedBy("old-worker");
        job.setLockedUntil(now.minusSeconds(60));

        entityManager.flush();

        int updated = summaryJobRepository.claimJob(
                job.getId(),
                "new-worker",
                now,
                now.plusSeconds(300)
        );

        assertEquals(1, updated);

        SummaryJob updatedJob = summaryJobRepository
                .findById(job.getId())
                .orElseThrow();

        assertEquals(JobStatus.PROCESSING, updatedJob.getStatus());
        assertEquals("new-worker", updatedJob.getLockedBy());
        assertTrue(
        Math.abs(
                java.time.Duration.between(
                        now.plusSeconds(300),
                        updatedJob.getLockedUntil()
                ).toNanos()
        ) <= 1000,
        "lockedUntil should be within 1 microsecond of the expected value"
);
    }

    @Test
    void claimJobDoesNotClaimQueuedJobWhoseRetryTimeIsInFutureTest() {

        Instant now = Instant.now();

        SummaryJob job = createJob(owner);
        job.setNextAttemptAt(now.plusSeconds(600));

        entityManager.flush();

        int updated = summaryJobRepository.claimJob(
                job.getId(),
                "worker-1",
                now,
                now.plusSeconds(300)
        );

        assertEquals(0, updated);

        SummaryJob unchangedJob = summaryJobRepository
                .findById(job.getId())
                .orElseThrow();

        assertEquals(JobStatus.QUEUED, unchangedJob.getStatus());
        assertNull(unchangedJob.getLockedBy());
    }

    @Test
    void claimJobDoesNotClaimProcessingJobWithActiveLeaseTest() {

        Instant now = Instant.now();

        SummaryJob job = createJob(owner);
        job.setStatus(JobStatus.PROCESSING);
        job.setLockedBy("worker-1");
        job.setLockedUntil(now.plusSeconds(600));

        entityManager.flush();

        int updated = summaryJobRepository.claimJob(
                job.getId(),
                "worker-2",
                now,
                now.plusSeconds(300)
        );

        assertEquals(0, updated);

        SummaryJob unchangedJob = summaryJobRepository
                .findById(job.getId())
                .orElseThrow();

        assertEquals("worker-1", unchangedJob.getLockedBy());
    }

    @Test
    void claimJobDoesNotClaimCompletedJobTest() {

        Instant now = Instant.now();

        SummaryJob job = createJob(owner);
        job.setStatus(JobStatus.DONE);
        job.setNextAttemptAt(now.minusSeconds(60));

        entityManager.flush();

        int updated = summaryJobRepository.claimJob(
                job.getId(),
                "worker-1",
                now,
                now.plusSeconds(300)
        );

        assertEquals(0, updated);
    }

    @Test
    void claimJobReturnsZeroWhenJobDoesNotExistTest() {

        Instant now = Instant.now();

        int updated = summaryJobRepository.claimJob(
                99999L,
                "worker-1",
                now,
                now.plusSeconds(300)
        );

        assertEquals(0, updated);
    }

    // --------------------------------------------------
    // HELPER
    // --------------------------------------------------

    private SummaryJob createJob(User jobOwner) {

        SummaryJob job = new SummaryJob(
                jobOwner,
                today.minusDays(30),
                today,
                DeliveryMethod.EMAIL
        );

        entityManager.persist(job);
        entityManager.flush();

        return job;
    }
}
