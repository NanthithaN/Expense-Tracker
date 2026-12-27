
package com.expensetracker.service;

import com.expensetracker.dto.SummaryDtos.SummaryCreateRequest;
import com.expensetracker.dto.SummaryDtos.SummaryJobResponse;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ForbiddenAccessException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.integration.FileStorageService;
import com.expensetracker.repository.SummaryJobRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.worker.SummaryJobWorker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SummaryServiceTest {

    @Mock
    private SummaryJobRepository summaryJobRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private SummaryJobWorker summaryJobWorker;

    @InjectMocks
    private SummaryService summaryService;

    private final Long ownerId = 1L;
    private final Long jobId = 10L;

    private final LocalDate fromDate = LocalDate.of(2026, 1, 1);
    private final LocalDate toDate = LocalDate.of(2026, 1, 31);

    private final Instant createdAt =
            Instant.parse("2026-01-01T10:00:00Z");

    private final Instant nextAttemptAt =
            Instant.parse("2026-01-01T10:05:00Z");

    private final Instant finishedAt =
            Instant.parse("2026-01-01T10:10:00Z");

    private User mockUser(Long id) {
        return mock(User.class, invocation ->
                invocation.getMethod().getName().equals("getId")
                        ? id
                        : org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation));
    }

    private SummaryJob mockJob(
            Long id,
            Long jobOwnerId,
            DeliveryMethod delivery,
            JobStatus status,
            String fileKey,
            String lastError,
            int attemptCount,
            Instant nextAttempt,
            Instant created,
            Instant finished
    ) {
        User owner = mockUser(jobOwnerId);

        return mock(SummaryJob.class, invocation -> {
            switch (invocation.getMethod().getName()) {
                case "getId":
                    return id;
                case "getOwner":
                    return owner;
                case "getPeriodFrom":
                    return fromDate;
                case "getPeriodTo":
                    return toDate;
                case "getDelivery":
                    return delivery;
                case "getStatus":
                    return status;
                case "getFileKey":
                    return fileKey;
                case "getLastError":
                    return lastError;
                case "getAttemptCount":
                    return attemptCount;
                case "getNextAttemptAt":
                    return nextAttempt;
                case "getCreatedAt":
                    return created;
                case "getFinishedAt":
                    return finished;
                default:
                    return org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation);
            }
        });
    }

    private SummaryJob queuedCsvJob() {
        return mockJob(
                jobId, ownerId,
                DeliveryMethod.CSV,
                JobStatus.QUEUED,
                null, null, 0,
                nextAttemptAt, createdAt, null
        );
    }

    private void stubOwnedJob(SummaryJob job) {
        when(summaryJobRepository.findByIdWithOwner(jobId))
                .thenReturn(Optional.of(job));
    }

    @Test
    void enqueueSuccessfullyTest() {
        User owner = mockUser(ownerId);

        SummaryJob savedJob = queuedCsvJob();

        when(userRepository.getReferenceById(ownerId))
                .thenReturn(owner);

        when(summaryJobRepository.save(any(SummaryJob.class)))
                .thenReturn(savedJob);

        SummaryCreateRequest request =
                new SummaryCreateRequest(
                        fromDate,
                        toDate,
                        DeliveryMethod.CSV
                );

        SummaryJobResponse response =
                summaryService.enqueue(ownerId, request);

        assertNotNull(response);
        assertEquals(jobId, response.id());
        assertEquals(ownerId, response.ownerId());
        assertEquals(fromDate, response.periodFrom());
        assertEquals(toDate, response.periodTo());
        assertEquals(DeliveryMethod.CSV, response.delivery());
        assertEquals(JobStatus.QUEUED, response.status());

        verify(userRepository).getReferenceById(ownerId);
        verify(summaryJobRepository).save(any(SummaryJob.class));
        verifyNoInteractions(summaryJobWorker);
    }

    @Test
    void enqueueRejectsInvalidDateRangeTest() {
        SummaryCreateRequest request =
                new SummaryCreateRequest(
                        toDate,
                        fromDate,
                        DeliveryMethod.CSV
                );

        assertThrows(
                BadRequestException.class,
                () -> summaryService.enqueue(ownerId, request)
        );

        verifyNoInteractions(userRepository);
        verify(summaryJobRepository, never()).save(any());
    }

    @Test
    void enqueueAllowsSameStartAndEndDateTest() {
        LocalDate sameDate = LocalDate.of(2026, 1, 15);

        User owner = mockUser(ownerId);
        SummaryJob savedJob = queuedCsvJob();

        when(userRepository.getReferenceById(ownerId))
                .thenReturn(owner);

        when(summaryJobRepository.save(any(SummaryJob.class)))
                .thenReturn(savedJob);

        SummaryCreateRequest request =
                new SummaryCreateRequest(
                        sameDate,
                        sameDate,
                        DeliveryMethod.CSV
                );

        SummaryJobResponse response =
                summaryService.enqueue(ownerId, request);

        assertNotNull(response);
        assertEquals(jobId, response.id());

        verify(summaryJobRepository).save(any(SummaryJob.class));
    }

    @Test
    void listReturnsAllJobsTest() {
        SummaryJob first = queuedCsvJob();

        SummaryJob second = mockJob(
                11L, ownerId,
                DeliveryMethod.EMAIL,
                JobStatus.DONE,
                null, null, 1,
                null, createdAt, finishedAt
        );

        when(summaryJobRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId))
                .thenReturn(List.of(first, second));

        List<SummaryJobResponse> result =
                summaryService.list(ownerId);

        assertEquals(2, result.size());
        assertEquals(jobId, result.get(0).id());
        assertEquals(11L, result.get(1).id());
        assertEquals(JobStatus.QUEUED, result.get(0).status());
        assertEquals(JobStatus.DONE, result.get(1).status());
    }

    @Test
    void listReturnsEmptyListTest() {
        when(summaryJobRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId))
                .thenReturn(List.of());

        List<SummaryJobResponse> result =
                summaryService.list(ownerId);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void getByIdReturnsOwnedJobTest() {
        SummaryJob job = queuedCsvJob();
        stubOwnedJob(job);

        SummaryJobResponse response =
                summaryService.getById(ownerId, jobId);

        assertNotNull(response);
        assertEquals(jobId, response.id());
        assertEquals(ownerId, response.ownerId());
        assertEquals(DeliveryMethod.CSV, response.delivery());
        assertEquals(JobStatus.QUEUED, response.status());

        verify(summaryJobRepository).findByIdWithOwner(jobId);
    }

    @Test
    void getByIdThrowsWhenJobDoesNotExistTest() {
        when(summaryJobRepository.findByIdWithOwner(jobId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> summaryService.getById(ownerId, jobId)
        );
    }

    @Test
    void getByIdRejectsAnotherUsersJobTest() {
        SummaryJob job = mockJob(
                jobId, 2L,
                DeliveryMethod.CSV,
                JobStatus.QUEUED,
                null, null, 0,
                nextAttemptAt, createdAt, null
        );

        stubOwnedJob(job);

        assertThrows(
                ForbiddenAccessException.class,
                () -> summaryService.getById(ownerId, jobId)
        );
    }

    @Test
    void downloadCsvSuccessfullyTest() {
        SummaryJob job = mockJob(
                jobId, ownerId,
                DeliveryMethod.CSV,
                JobStatus.DONE,
                "summaries/report.csv",
                null, 1,
                null, createdAt, finishedAt
        );

        stubOwnedJob(job);

        byte[] expected = "date,amount\n2026-01-01,100".getBytes();

        when(fileStorageService.load("summaries/report.csv"))
                .thenReturn(expected);

        byte[] result = summaryService.downloadCsv(ownerId, jobId);

        assertArrayEquals(expected, result);

        verify(fileStorageService).load("summaries/report.csv");
    }

    @Test
    void downloadCsvRejectsNonCsvDeliveryTest() {
        SummaryJob job = mockJob(
                jobId, ownerId,
                DeliveryMethod.EMAIL,
                JobStatus.DONE,
                "some-file",
                null, 1,
                null, createdAt, finishedAt
        );

        stubOwnedJob(job);

        assertThrows(
                BadRequestException.class,
                () -> summaryService.downloadCsv(ownerId, jobId)
        );

        verifyNoInteractions(fileStorageService);
    }

    @Test
    void downloadCsvRejectsQueuedJobTest() {
        SummaryJob job = mockJob(
                jobId, ownerId,
                DeliveryMethod.CSV,
                JobStatus.QUEUED,
                "summaries/report.csv",
                null, 0,
                nextAttemptAt, createdAt, null
        );

        stubOwnedJob(job);

        assertThrows(
                ConflictException.class,
                () -> summaryService.downloadCsv(ownerId, jobId)
        );

        verifyNoInteractions(fileStorageService);
    }

    @Test
    void downloadCsvRejectsProcessingJobTest() {
        SummaryJob job = mockJob(
                jobId, ownerId,
                DeliveryMethod.CSV,
                JobStatus.PROCESSING,
                "summaries/report.csv",
                null, 1,
                null, createdAt, null
        );

        stubOwnedJob(job);

        assertThrows(
                ConflictException.class,
                () -> summaryService.downloadCsv(ownerId, jobId)
        );

        verifyNoInteractions(fileStorageService);
    }

    @Test
    void downloadCsvRejectsFailedJobTest() {
        SummaryJob job = mockJob(
                jobId, ownerId,
                DeliveryMethod.CSV,
                JobStatus.FAILED,
                "summaries/report.csv",
                "Generation failed", 3,
                null, createdAt, null
        );

        stubOwnedJob(job);

        assertThrows(
                ConflictException.class,
                () -> summaryService.downloadCsv(ownerId, jobId)
        );

        verifyNoInteractions(fileStorageService);
    }

    @Test
    void downloadCsvRejectsDoneJobWithoutFileKeyTest() {
        SummaryJob job = mockJob(
                jobId, ownerId,
                DeliveryMethod.CSV,
                JobStatus.DONE,
                null,
                null, 1,
                null, createdAt, finishedAt
        );

        stubOwnedJob(job);

        assertThrows(
                ConflictException.class,
                () -> summaryService.downloadCsv(ownerId, jobId)
        );

        verifyNoInteractions(fileStorageService);
    }

    @Test
    void downloadCsvThrowsWhenJobDoesNotExistTest() {
        when(summaryJobRepository.findByIdWithOwner(jobId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> summaryService.downloadCsv(ownerId, jobId)
        );

        verifyNoInteractions(fileStorageService);
    }

    @Test
    void downloadCsvRejectsAnotherUsersJobTest() {
        SummaryJob job = mockJob(
                jobId, 2L,
                DeliveryMethod.CSV,
                JobStatus.DONE,
                "summaries/report.csv",
                null, 1,
                null, createdAt, finishedAt
        );

        stubOwnedJob(job);

        assertThrows(
                ForbiddenAccessException.class,
                () -> summaryService.downloadCsv(ownerId, jobId)
        );

        verifyNoInteractions(fileStorageService);
    }
}
