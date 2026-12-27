package com.expensetracker.service;

import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.SummaryJobRepository;
import com.expensetracker.worker.SummaryJobWorker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminJobServiceTest {

    @Mock private SummaryJobRepository summaryJobRepository;
    @Mock private SummaryJobWorker summaryJobWorker;
    @InjectMocks private AdminJobService service;

    @Test
    void listsGetsAndRetriesFailedJobs() {
        User u = new User("A", "a@test.com", "pw", Role.USER);
        SummaryJob job = new SummaryJob(u, LocalDate.now(), LocalDate.now(), DeliveryMethod.CSV);
        job.setStatus(JobStatus.FAILED);
        job.setLastError("SMTP down");

        when(summaryJobRepository.findAllWithOwnerOrderByCreatedAtDesc()).thenReturn(List.of(job));
        when(summaryJobRepository.findByStatusWithOwnerOrderByCreatedAtDesc(JobStatus.FAILED)).thenReturn(List.of(job));
        when(summaryJobRepository.findByIdWithOwner(1L)).thenReturn(Optional.of(job));
        when(summaryJobRepository.findByIdWithOwner(99L)).thenReturn(Optional.empty());
        when(summaryJobRepository.save(any())).thenReturn(job);

        assertEquals(1, service.listJobs(null).size());
        assertEquals(1, service.listJobs(JobStatus.FAILED).size());
        assertEquals("a@test.com", service.getJob(1L).ownerEmail());
        assertThrows(ResourceNotFoundException.class, () -> service.getJob(99L));

        assertEquals(JobStatus.QUEUED, service.retryJob(1L).status());

        job.setStatus(JobStatus.DONE);
        assertThrows(ConflictException.class, () -> service.retryJob(1L));
    }
}
