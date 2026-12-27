
package com.expensetracker.service;

import com.expensetracker.dto.AdminJobDtos.AdminJobResponse;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.SummaryJobRepository;
import com.expensetracker.worker.SummaryJobWorker;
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
class AdminJobServiceTest {

    @Mock
    private SummaryJobRepository summaryJobRepository;

    @Mock
    private SummaryJobWorker summaryJobWorker;

    @Mock
    private SummaryJob job;

    private AdminJobService adminJobService;

    @BeforeEach
    void setUp() {
        adminJobService = new AdminJobService(
                summaryJobRepository,
                summaryJobWorker
        );
    }

    private void prepareJob(SummaryJob summaryJob, Long id) {
        User jobOwner = mock(User.class);

        when(summaryJob.getId()).thenReturn(id);
        when(summaryJob.getOwner()).thenReturn(jobOwner);
        when(jobOwner.getId()).thenReturn(100L);
        when(jobOwner.getEmail()).thenReturn("user@gmail.com");
    }

    // 1. List all jobs when status is null
    @Test
    void listJobsWithoutStatusTest() {
        prepareJob(job, 1L);

        when(summaryJobRepository.findAllWithOwnerOrderByCreatedAtDesc())
                .thenReturn(List.of(job));

        List<AdminJobResponse> result = adminJobService.listJobs(null);

        assertNotNull(result);
        assertEquals(1, result.size());

        verify(summaryJobRepository)
                .findAllWithOwnerOrderByCreatedAtDesc();

        verify(summaryJobRepository, never())
                .findByStatusWithOwnerOrderByCreatedAtDesc(any());
    }

    // 2. List jobs filtered by status
    @Test
    void listJobsWithStatusTest() {
        prepareJob(job, 1L);

        when(summaryJobRepository.findByStatusWithOwnerOrderByCreatedAtDesc(JobStatus.FAILED))
                .thenReturn(List.of(job));

        List<AdminJobResponse> result =
                adminJobService.listJobs(JobStatus.FAILED);

        assertNotNull(result);
        assertEquals(1, result.size());

        verify(summaryJobRepository)
                .findByStatusWithOwnerOrderByCreatedAtDesc(JobStatus.FAILED);

        verify(summaryJobRepository, never())
                .findAllWithOwnerOrderByCreatedAtDesc();
    }

    // 3. List jobs when repository returns an empty list
    @Test
    void listJobsEmptyTest() {
        when(summaryJobRepository.findAllWithOwnerOrderByCreatedAtDesc())
                .thenReturn(List.of());

        List<AdminJobResponse> result = adminJobService.listJobs(null);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // 4. Get an existing job
    @Test
    void getJobSuccessTest() {
        prepareJob(job, 1L);

        when(summaryJobRepository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job));

        AdminJobResponse result = adminJobService.getJob(1L);

        assertNotNull(result);

        verify(summaryJobRepository).findByIdWithOwner(1L);
    }

    // 5. Get a job that does not exist
    @Test
    void getJobNotFoundTest() {
        when(summaryJobRepository.findByIdWithOwner(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> adminJobService.getJob(99L)
        );

        verify(summaryJobRepository).findByIdWithOwner(99L);
    }

    // 6. Retry a FAILED job successfully
    @Test
    void retryFailedJobTest() {
        prepareJob(job, 1L);

        when(job.getStatus()).thenReturn(JobStatus.FAILED);
        when(job.getLastError()).thenReturn("Previous failure");
        when(job.getErrorHistory()).thenReturn(null);

        when(summaryJobRepository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job), Optional.of(job));

        when(summaryJobRepository.save(job)).thenReturn(job);

        AdminJobResponse result = adminJobService.retryJob(1L);

        assertNotNull(result);

        verify(job).setErrorHistory(argThat(
                history -> history.contains("Manual retry/process triggered")
                        && history.contains("Previous failure")
        ));

        verify(job).setLastError(null);
        verify(job).setAttemptCount(0);
        verify(job).setStatus(JobStatus.QUEUED);
        verify(job).setNextAttemptAt(any());
        verify(job).setFinishedAt(null);
        verify(job).setLockedBy(null);
        verify(job).setLockedUntil(null);

        verify(summaryJobRepository).save(job);
        verify(summaryJobWorker).processSingleJob(eq(1L), any());
        verify(summaryJobRepository, times(2)).findByIdWithOwner(1L);
    }

    // 7. Retry a QUEUED job
    @Test
    void retryQueuedJobTest() {
        prepareJob(job, 1L);

        when(job.getStatus()).thenReturn(JobStatus.QUEUED);
        when(job.getLastError()).thenReturn(null);
        when(job.getErrorHistory()).thenReturn(null);

        when(summaryJobRepository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job), Optional.of(job));

        when(summaryJobRepository.save(job)).thenReturn(job);

        AdminJobResponse result = adminJobService.retryJob(1L);

        assertNotNull(result);

        verify(job).setStatus(JobStatus.QUEUED);
        verify(job).setAttemptCount(0);

        verify(job).setErrorHistory(argThat(
                history -> history.contains("previous error: none")
        ));

        verify(summaryJobWorker).processSingleJob(eq(1L), any());
    }

    // 8. Reject retry when job status is DONE
    @Test
void retryJobWithInvalidStatusTest() {
    when(job.getStatus()).thenReturn(JobStatus.DONE);

    when(summaryJobRepository.findByIdWithOwner(1L))
            .thenReturn(Optional.of(job));

    assertThrows(
            ConflictException.class,
            () -> adminJobService.retryJob(1L)
    );

    verify(summaryJobRepository, never()).save(any());
    verify(summaryJobWorker, never()).processSingleJob(any(), any());
}

    // 9. Retry a job that does not exist
    @Test
    void retryJobNotFoundTest() {
        when(summaryJobRepository.findByIdWithOwner(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> adminJobService.retryJob(99L)
        );

        verify(summaryJobRepository, never()).save(any());
        verify(summaryJobWorker, never()).processSingleJob(any(), any());
    }

    // 10. Append to existing error history
    @Test
    void retryJobAppendsExistingHistoryTest() {
        prepareJob(job, 1L);

        when(job.getStatus()).thenReturn(JobStatus.FAILED);
        when(job.getLastError()).thenReturn("New failure");
        when(job.getErrorHistory()).thenReturn("Previous history");

        when(summaryJobRepository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job), Optional.of(job));

        when(summaryJobRepository.save(job)).thenReturn(job);

        adminJobService.retryJob(1L);

        ArgumentCaptor<String> captor =
                ArgumentCaptor.forClass(String.class);

        verify(job).setErrorHistory(captor.capture());

        String history = captor.getValue();

        assertTrue(history.startsWith("Previous history"));
        assertTrue(history.contains("\n"));
        assertTrue(history.contains("New failure"));
        assertTrue(history.contains("Manual retry/process triggered"));
    }

    // 11. Handle blank existing history
    @Test
    void retryJobWithBlankHistoryTest() {
        prepareJob(job, 1L);

        when(job.getStatus()).thenReturn(JobStatus.FAILED);
        when(job.getLastError()).thenReturn(null);
        when(job.getErrorHistory()).thenReturn("   ");

        when(summaryJobRepository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job), Optional.of(job));

        when(summaryJobRepository.save(job)).thenReturn(job);

        adminJobService.retryJob(1L);

        ArgumentCaptor<String> captor =
                ArgumentCaptor.forClass(String.class);

        verify(job).setErrorHistory(captor.capture());

        String history = captor.getValue();

        assertTrue(history.contains("Manual retry/process triggered"));
        assertTrue(history.contains("previous error: none"));
        assertFalse(history.startsWith("   "));
    }

    // 12. Truncate error history to 4000 characters
    @Test
    void retryJobTruncatesLongHistoryTest() {
        prepareJob(job, 1L);

        String existingHistory = "A".repeat(4500);

        when(job.getStatus()).thenReturn(JobStatus.FAILED);
        when(job.getLastError()).thenReturn("Old error");
        when(job.getErrorHistory()).thenReturn(existingHistory);

        when(summaryJobRepository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job), Optional.of(job));

        when(summaryJobRepository.save(job)).thenReturn(job);

        adminJobService.retryJob(1L);

        ArgumentCaptor<String> captor =
                ArgumentCaptor.forClass(String.class);

        verify(job).setErrorHistory(captor.capture());

        String updatedHistory = captor.getValue();

        assertEquals(4000, updatedHistory.length());
        assertTrue(updatedHistory.contains("Manual retry/process triggered"));
    }

    // 13. Return saved job when refreshed job is not found
    @Test
    void retryJobUsesSavedJobWhenRefreshNotFoundTest() {
        prepareJob(job, 1L);

        when(job.getStatus()).thenReturn(JobStatus.FAILED);
        when(job.getLastError()).thenReturn(null);
        when(job.getErrorHistory()).thenReturn(null);

        when(summaryJobRepository.findByIdWithOwner(1L))
                .thenReturn(Optional.of(job), Optional.empty());

        when(summaryJobRepository.save(job)).thenReturn(job);

        AdminJobResponse result = adminJobService.retryJob(1L);

        assertNotNull(result);

        verify(summaryJobRepository).save(job);
        verify(summaryJobWorker).processSingleJob(eq(1L), any());
        verify(summaryJobRepository, times(2)).findByIdWithOwner(1L);
    }
}
