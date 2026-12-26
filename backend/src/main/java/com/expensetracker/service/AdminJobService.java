package com.expensetracker.service;

import com.expensetracker.dto.AdminJobDtos.AdminJobResponse;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.SummaryJobRepository;
import com.expensetracker.worker.SummaryJobWorker;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class AdminJobService {

    private final SummaryJobRepository summaryJobRepository;
    private final SummaryJobWorker summaryJobWorker;

    public AdminJobService(
            SummaryJobRepository summaryJobRepository,
            @Lazy SummaryJobWorker summaryJobWorker
    ) {
        this.summaryJobRepository = summaryJobRepository;
        this.summaryJobWorker = summaryJobWorker;
    }

    @Transactional(readOnly = true)
    public List<AdminJobResponse> listJobs(JobStatus status) {
        List<SummaryJob> jobs = status == null
                ? summaryJobRepository.findAllWithOwnerOrderByCreatedAtDesc()
                : summaryJobRepository.findByStatusWithOwnerOrderByCreatedAtDesc(status);
        return jobs.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public AdminJobResponse getJob(Long id) {
        SummaryJob job = summaryJobRepository.findByIdWithOwner(id)
                .orElseThrow(() -> new ResourceNotFoundException("Summary job not found: " + id));
        return toResponse(job);
    }

    @Transactional
    public AdminJobResponse retryJob(Long id) {
        SummaryJob job = summaryJobRepository.findByIdWithOwner(id)
                .orElseThrow(() -> new ResourceNotFoundException("Summary job not found: " + id));
        if (job.getStatus() != JobStatus.FAILED && job.getStatus() != JobStatus.QUEUED) {
            throw new ConflictException("Only FAILED or QUEUED jobs can be manually retried or processed");
        }
        String historyEntry = "[" + Instant.now() + "] Manual retry/process triggered; previous error: "
                + (job.getLastError() == null ? "none" : job.getLastError());
        String existingHistory = job.getErrorHistory();
        String updatedHistory = (existingHistory == null || existingHistory.isBlank())
                ? historyEntry
                : existingHistory + "\n" + historyEntry;
        if (updatedHistory.length() > 4000) {
            updatedHistory = updatedHistory.substring(updatedHistory.length() - 4000);
        }

        job.setErrorHistory(updatedHistory);
        job.setLastError(null);
        job.setAttemptCount(0);
        job.setStatus(JobStatus.QUEUED);
        job.setNextAttemptAt(Instant.now());
        job.setFinishedAt(null);
        job.setLockedBy(null);
        job.setLockedUntil(null);

        SummaryJob saved = summaryJobRepository.save(job);
        summaryJobWorker.processSingleJob(saved.getId(), Instant.now());
        SummaryJob refreshed = summaryJobRepository.findByIdWithOwner(saved.getId()).orElse(saved);
        return toResponse(refreshed);
    }

    private AdminJobResponse toResponse(SummaryJob j) {
        return new AdminJobResponse(
                j.getId(),
                j.getOwner().getId(),
                j.getOwner().getEmail(),
                j.getPeriodFrom(),
                j.getPeriodTo(),
                j.getDelivery(),
                j.getStatus(),
                j.getFileKey(),
                j.getLastError(),
                j.getErrorHistory(),
                j.getAttemptCount(),
                j.getNextAttemptAt(),
                j.getCreatedAt(),
                j.getFinishedAt()
        );
    }
}
