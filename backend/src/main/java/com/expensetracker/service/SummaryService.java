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
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class SummaryService {

    private final SummaryJobRepository summaryJobRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final SummaryJobWorker summaryJobWorker;

    public SummaryService(
            SummaryJobRepository summaryJobRepository,
            UserRepository userRepository,
            FileStorageService fileStorageService,
            @Lazy SummaryJobWorker summaryJobWorker
    ) {
        this.summaryJobRepository = summaryJobRepository;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
        this.summaryJobWorker = summaryJobWorker;
    }

    @Transactional
    public SummaryJobResponse enqueue(Long ownerId, SummaryCreateRequest request) {
        if (request.periodFrom().isAfter(request.periodTo())) {
            throw new BadRequestException("periodFrom must be on or before periodTo");
        }
        User owner = userRepository.getReferenceById(ownerId);
        SummaryJob job = summaryJobRepository.save(
                new SummaryJob(owner, request.periodFrom(), request.periodTo(), request.delivery())
        );
        // Process immediately so the user gets their summary report right away
        summaryJobWorker.processSingleJob(job.getId(), Instant.now());
        SummaryJob refreshed = summaryJobRepository.findByIdWithOwner(job.getId()).orElse(job);
        return toResponse(refreshed);
    }

    @Transactional(readOnly = true)
    public List<SummaryJobResponse> list(Long ownerId) {
        return summaryJobRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SummaryJobResponse getById(Long ownerId, Long id) {
        return toResponse(getOwnedJob(ownerId, id));
    }

    @Transactional(readOnly = true)
    public byte[] downloadCsv(Long ownerId, Long id) {
        SummaryJob job = getOwnedJob(ownerId, id);
        if (job.getDelivery() != DeliveryMethod.CSV) {
            throw new BadRequestException("Only CSV summary jobs support download");
        }
        if (job.getStatus() != JobStatus.DONE || job.getFileKey() == null) {
            throw new ConflictException("Summary CSV is not ready yet");
        }
        return fileStorageService.load(job.getFileKey());
    }

    private SummaryJob getOwnedJob(Long ownerId, Long id) {
        SummaryJob job = summaryJobRepository.findByIdWithOwner(id)
                .orElseThrow(() -> new ResourceNotFoundException("Summary job not found: " + id));
        if (!job.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenAccessException("You do not have access to this summary job");
        }
        return job;
    }

    private SummaryJobResponse toResponse(SummaryJob j) {
        return new SummaryJobResponse(
                j.getId(),
                j.getOwner().getId(),
                j.getPeriodFrom(),
                j.getPeriodTo(),
                j.getDelivery(),
                j.getStatus(),
                j.getFileKey(),
                j.getLastError(),
                j.getAttemptCount(),
                j.getNextAttemptAt(),
                j.getCreatedAt(),
                j.getFinishedAt()
        );
    }
}
