package com.expensetracker.unit;

import com.expensetracker.config.AppProperties;
import com.expensetracker.entity.*;
import com.expensetracker.repository.SummaryJobRepository;
import com.expensetracker.service.SummaryGeneratorTemplate;
import com.expensetracker.worker.SummaryJobWorker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SummaryJobWorkerTest {

    @Mock
    private SummaryJobRepository summaryJobRepository;

    @Mock
    private SummaryGeneratorTemplate csvGenerator;

    private SummaryJobWorker worker;

    @BeforeEach
    void setUp() {
        when(csvGenerator.supports()).thenReturn(DeliveryMethod.CSV);
        AppProperties props = new AppProperties(
                new AppProperties.Jwt("test-secret-at-least-32-characters-long", 3600000),
                new AppProperties.Storage("./target/tmp"),
                new AppProperties.Mail("test@local"),
                new AppProperties.Worker(true, 2000, 10, 60, 5),
                new AppProperties.Cors(List.of("http://localhost:5173"))
        );
        worker = new SummaryJobWorker(summaryJobRepository, List.of(csvGenerator), props);
    }

    @Test
    void exponentialBackoffFollowsTwoPowerAttempt() {
        assertEquals(2L, worker.calculateBackoffSeconds(1));
        assertEquals(4L, worker.calculateBackoffSeconds(2));
        assertEquals(8L, worker.calculateBackoffSeconds(3));
        assertEquals(16L, worker.calculateBackoffSeconds(4));
    }

    @Test
    void marksJobDoneWhenGeneratorSucceeds() {
        User owner = new User("User", "u@test.com", "hash", Role.USER);
        SummaryJob job = new SummaryJob(owner, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), DeliveryMethod.CSV);
        Instant now = Instant.now();

        when(summaryJobRepository.claimJob(eq(1L), any(), eq(now), any())).thenReturn(1);
        when(summaryJobRepository.findByIdWithOwner(1L)).thenReturn(Optional.of(job));
        when(csvGenerator.generateAndDeliver(job)).thenReturn("summary-1-1.csv");

        assertTrue(worker.processSingleJob(1L, now));
        assertEquals(JobStatus.DONE, job.getStatus());
        assertEquals("summary-1-1.csv", job.getFileKey());
        assertNotNull(job.getFinishedAt());
    }

    @Test
    void retriesWithBackoffBeforeMaxAttemptsAndFailsOnFifth() {
        User owner = new User("User", "u@test.com", "hash", Role.USER);
        SummaryJob job = new SummaryJob(owner, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), DeliveryMethod.CSV);
        job.setAttemptCount(3);
        Instant now = Instant.now();

        when(summaryJobRepository.claimJob(eq(2L), any(), eq(now), any())).thenReturn(1);
        when(summaryJobRepository.findByIdWithOwner(2L)).thenReturn(Optional.of(job));
        when(csvGenerator.generateAndDeliver(job)).thenThrow(new RuntimeException("Provider down"));

        // 4th attempt -> QUEUED with 16s backoff
        assertFalse(worker.processSingleJob(2L, now));
        assertEquals(JobStatus.QUEUED, job.getStatus());
        assertEquals(4, job.getAttemptCount());
        assertEquals(now.plusSeconds(16), job.getNextAttemptAt());
        assertNull(job.getFinishedAt());

        // 5th attempt -> FAILED permanently
        assertFalse(worker.processSingleJob(2L, now.plusSeconds(16)));
        assertEquals(JobStatus.FAILED, job.getStatus());
        assertEquals(5, job.getAttemptCount());
        assertNotNull(job.getFinishedAt());
        assertEquals("Provider down", job.getLastError());
    }

    @Test
    void skipsJobWhenAlreadyClaimedByAnotherWorker() {
        Instant now = Instant.now();
        when(summaryJobRepository.claimJob(eq(99L), any(), eq(now), any())).thenReturn(0);
        assertFalse(worker.processSingleJob(99L, now));
        verify(summaryJobRepository, never()).findByIdWithOwner(any());
    }
}
