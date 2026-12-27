
package com.expensetracker.worker;

import com.expensetracker.config.AppProperties;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.repository.SummaryJobRepository;
import com.expensetracker.service.SummaryGeneratorTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SummaryJobWorkerTest {

    private SummaryJobRepository repository;
    private SummaryGeneratorTemplate generator;
    private AppProperties appProperties;
    private SummaryJobWorker worker;

    private final Instant now = Instant.parse("2026-12-27T10:00:00Z");

    private final DeliveryMethod delivery =
            DeliveryMethod.values()[0];

    @BeforeEach
    void setUp() {
        repository = mock(SummaryJobRepository.class);
        generator = mock(SummaryGeneratorTemplate.class);

        appProperties = createProperties(true, 5, 30, 3);

        when(generator.supports()).thenReturn(delivery);

        worker = new SummaryJobWorker(
                repository,
                List.of(generator),
                appProperties
        );
    }

    private AppProperties createProperties(
            boolean enabled,
            int batchSize,
            int leaseSeconds,
            int maxAttempts
    ) {
        return new AppProperties(
                new AppProperties.Jwt(
                        "expense-tracker-test-secret-12345678901234567890",
                        3600000
                ),
                new AppProperties.Storage("storage"),
                new AppProperties.Mail("test@gmail.com"),
                new AppProperties.Worker(
                        enabled,
                        1000,
                        batchSize,
                        leaseSeconds,
                        maxAttempts
                ),
                new AppProperties.Cors(
                        List.of("http://localhost:3000")
                )
        );
    }

    private SummaryJob createJob(int attemptCount) {
        SummaryJob job = mock(SummaryJob.class);

        when(job.getAttemptCount()).thenReturn(attemptCount);
        when(job.getDelivery()).thenReturn(delivery);

        return job;
    }

    // ------------------------------------------------
    // Constructor and polling tests
    // ------------------------------------------------

    @Test
    void constructorTest() {
        assertNotNull(worker);
    }

    @Test
    void pollWhenWorkerDisabledTest() {
        AppProperties disabledProperties =
                createProperties(false, 5, 30, 3);

        SummaryJobWorker disabledWorker =
                new SummaryJobWorker(
                        repository,
                        List.of(generator),
                        disabledProperties
                );

        disabledWorker.pollAndProcess();

        verifyNoInteractions(repository);
    }

    @Test
    void pollWhenNoEligibleJobsTest() {
        when(repository.findEligibleJobIds(
                any(Instant.class),
                any(PageRequest.class)
        )).thenReturn(List.of());

        worker.pollAndProcess();

        verify(repository).findEligibleJobIds(
                any(Instant.class),
                any(PageRequest.class)
        );

        verify(repository, never()).claimJob(
                anyLong(),
                anyString(),
                any(Instant.class),
                any(Instant.class)
        );
    }

    @Test
    void pollProcessesEligibleJobsTest() {
        when(repository.findEligibleJobIds(
                any(Instant.class),
                any(PageRequest.class)
        )).thenReturn(List.of(1L, 2L));

        when(repository.claimJob(
                anyLong(),
                anyString(),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(0);

        worker.pollAndProcess();

        verify(repository).findEligibleJobIds(
                any(Instant.class),
                any(PageRequest.class)
        );

        verify(repository, times(2)).claimJob(
                anyLong(),
                anyString(),
                any(Instant.class),
                any(Instant.class)
        );
    }

    @Test
    void pollUsesMinimumBatchSizeOfOneTest() {
        AppProperties properties =
                createProperties(true, 0, 30, 3);

        SummaryJobWorker customWorker =
                new SummaryJobWorker(
                        repository,
                        List.of(generator),
                        properties
                );

        when(repository.findEligibleJobIds(
                any(Instant.class),
                any(PageRequest.class)
        )).thenReturn(List.of());

        customWorker.pollAndProcess();

        ArgumentCaptor<PageRequest> captor =
                ArgumentCaptor.forClass(PageRequest.class);

        verify(repository).findEligibleJobIds(
                any(Instant.class),
                captor.capture()
        );

        assertEquals(1, captor.getValue().getPageSize());
    }

    // ------------------------------------------------
    // Job claiming tests
    // ------------------------------------------------

    @Test
    void jobClaimFailedTest() {
        when(repository.claimJob(
                eq(1L),
                anyString(),
                eq(now),
                any(Instant.class)
        )).thenReturn(0);

        boolean result = worker.processSingleJob(1L, now);

        assertFalse(result);

        verify(repository, never()).findByIdWithOwner(anyLong());
        verify(repository, never()).save(any());
    }

    @Test
    void jobNotFoundAfterClaimTest() {
        when(repository.claimJob(
                eq(1L),
                anyString(),
                eq(now),
                any(Instant.class)
        )).thenReturn(1);

        when(repository.findByIdWithOwner(1L))
                .thenReturn(Optional.empty());

        boolean result = worker.processSingleJob(1L, now);

        assertFalse(result);

        verify(repository).claimJob(
                eq(1L),
                anyString(),
                eq(now),
                any(Instant.class)
        );

        verify(repository, never()).save(any());
    }

    @Test
    void successfulJobProcessingTest() throws Exception {
        SummaryJob job = createJob(0);

        when(repository.claimJob(
                eq(1L),
                anyString(),
                eq(now),
                any(Instant.class)
        )).thenReturn(1);

        when(repository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job));

        when(generator.generateAndDeliver(job))
                .thenReturn("summary/report.pdf");

        boolean result = worker.processSingleJob(1L, now);

        assertTrue(result);

        verify(job).setAttemptCount(1);
        verify(job).setFileKey("summary/report.pdf");
        verify(job).setStatus(JobStatus.DONE);
        verify(job).setLastError(null);
        verify(job).setLockedBy(null);
        verify(job).setLockedUntil(null);
        verify(job).setFinishedAt(any(Instant.class));

        verify(repository).save(job);
    }

    // ------------------------------------------------
    // Generator tests
    // ------------------------------------------------

    @Test
    void missingGeneratorTest() {
        SummaryJob job = createJob(0);

        SummaryJobWorker workerWithoutGenerator =
                new SummaryJobWorker(
                        repository,
                        List.of(),
                        appProperties
                );

        when(repository.claimJob(
                eq(1L),
                anyString(),
                eq(now),
                any(Instant.class)
        )).thenReturn(1);

        when(repository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job));

        boolean result =
                workerWithoutGenerator.processSingleJob(1L, now);

        assertFalse(result);

        verify(job).setAttemptCount(1);
        verify(job).setStatus(JobStatus.QUEUED);
        verify(job).setLockedBy(null);
        verify(job).setLockedUntil(null);
        verify(job).setLastError(
                contains("No summary generator registered")
        );

        verify(job).setNextAttemptAt(now.plusSeconds(2));

        verify(repository).save(job);
    }

    @Test
    void generatorFailureShouldRequeueJobTest() throws Exception {
        SummaryJob job = createJob(0);

        when(repository.claimJob(
                eq(1L),
                anyString(),
                eq(now),
                any(Instant.class)
        )).thenReturn(1);

        when(repository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job));

        when(generator.generateAndDeliver(job))
                .thenThrow(new RuntimeException("Email delivery failed"));

        boolean result = worker.processSingleJob(1L, now);

        assertFalse(result);

        verify(job).setAttemptCount(1);
        verify(job).setLastError("Email delivery failed");
        verify(job).setLockedBy(null);
        verify(job).setLockedUntil(null);
        verify(job).setStatus(JobStatus.QUEUED);
        verify(job).setNextAttemptAt(now.plusSeconds(2));

        verify(repository).save(job);
    }

    @Test
    void generatorFailureWithNullMessageTest() throws Exception {
        SummaryJob job = createJob(0);

        when(repository.claimJob(
                eq(1L),
                anyString(),
                eq(now),
                any(Instant.class)
        )).thenReturn(1);

        when(repository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job));

        when(generator.generateAndDeliver(job))
                .thenThrow(new RuntimeException((String) null));

        boolean result = worker.processSingleJob(1L, now);

        assertFalse(result);

        verify(job).setLastError("RuntimeException");
        verify(job).setStatus(JobStatus.QUEUED);
        verify(repository).save(job);
    }

    @Test
    void generatorFailureWithLongMessageTest() throws Exception {
        SummaryJob job = createJob(0);

        String longMessage = "A".repeat(1200);

        when(repository.claimJob(
                eq(1L),
                anyString(),
                eq(now),
                any(Instant.class)
        )).thenReturn(1);

        when(repository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job));

        when(generator.generateAndDeliver(job))
                .thenThrow(new RuntimeException(longMessage));

        boolean result = worker.processSingleJob(1L, now);

        assertFalse(result);

        ArgumentCaptor<String> errorCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(job).setLastError(errorCaptor.capture());

        assertEquals(1000, errorCaptor.getValue().length());
        assertEquals("A".repeat(1000), errorCaptor.getValue());

        verify(repository).save(job);
    }

    // ------------------------------------------------
    // Maximum attempts and retry tests
    // ------------------------------------------------

    @Test
    void maximumAttemptsShouldMarkJobFailedTest() throws Exception {
        SummaryJob job = createJob(0);

        AppProperties properties =
                createProperties(true, 5, 30, 1);

        SummaryJobWorker maxAttemptWorker =
                new SummaryJobWorker(
                        repository,
                        List.of(generator),
                        properties
                );

        when(repository.claimJob(
                eq(1L),
                anyString(),
                eq(now),
                any(Instant.class)
        )).thenReturn(1);

        when(repository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job));

        when(generator.generateAndDeliver(job))
                .thenThrow(new RuntimeException("Delivery failed"));

        boolean result =
                maxAttemptWorker.processSingleJob(1L, now);

        assertFalse(result);

        verify(job).setAttemptCount(1);
        verify(job).setStatus(JobStatus.FAILED);
        verify(job).setFinishedAt(any(Instant.class));

        verify(job, never()).setNextAttemptAt(any(Instant.class));

        verify(repository).save(job);
    }

    
@Test
void previousAttemptsShouldBeCountedTest() throws Exception {
    SummaryJob job = createJob(1);

    when(repository.claimJob(
            eq(1L),
            anyString(),
            eq(now),
            any(Instant.class)
    )).thenReturn(1);

    when(repository.findByIdWithOwner(1L))
            .thenReturn(Optional.of(job));

    when(generator.generateAndDeliver(job))
            .thenThrow(new RuntimeException("Temporary failure"));

    boolean result = worker.processSingleJob(1L, now);

    assertFalse(result);

    verify(job).setAttemptCount(2);
    verify(job).setLastError("Temporary failure");
    verify(job).setLockedBy(null);
    verify(job).setLockedUntil(null);
    verify(job).setStatus(JobStatus.QUEUED);
    verify(job).setNextAttemptAt(now.plusSeconds(4));

    verify(job, never()).setFinishedAt(any(Instant.class));

    verify(repository).save(job);
}


    // ------------------------------------------------
    // Exponential backoff tests
    // ------------------------------------------------

    @Test
    void calculateBackoffForAttemptOneTest() {
        assertEquals(2, worker.calculateBackoffSeconds(1));
    }

    @Test
    void calculateBackoffForAttemptTwoTest() {
        assertEquals(4, worker.calculateBackoffSeconds(2));
    }

    @Test
    void calculateBackoffForAttemptThreeTest() {
        assertEquals(8, worker.calculateBackoffSeconds(3));
    }

    @Test
    void calculateBackoffForAttemptFourTest() {
        assertEquals(16, worker.calculateBackoffSeconds(4));
    }

    @Test
    void calculateBackoffForZeroAttemptTest() {
        assertEquals(1, worker.calculateBackoffSeconds(0));
    }

    @Test
    void calculateBackoffMaximumLimitTest() {
        assertEquals(1024, worker.calculateBackoffSeconds(10));
        assertEquals(1024, worker.calculateBackoffSeconds(11));
        assertEquals(1024, worker.calculateBackoffSeconds(20));
    }
}
