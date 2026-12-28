package com.expensetracker.worker;

import com.expensetracker.config.AppProperties;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.repository.SummaryJobRepository;
import com.expensetracker.service.SummaryGeneratorTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Scheduled consumer worker implementing the Producer-Consumer pattern over summary_job.
 * Supports atomic lease claiming, expired lease recovery, and 5-attempt exponential backoff
 * (2s, 4s, 8s, 16s, then FAILED).
 */
@Component
public class SummaryJobWorker {

    private static final Logger log = LoggerFactory.getLogger(SummaryJobWorker.class);

    private final SummaryJobRepository summaryJobRepository;
    private final Map<DeliveryMethod, SummaryGeneratorTemplate> generators;
    private final AppProperties appProperties;
    private final String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

    public SummaryJobWorker(
            SummaryJobRepository summaryJobRepository,
            List<SummaryGeneratorTemplate> generatorList,
            AppProperties appProperties
    ) {
        this.summaryJobRepository = summaryJobRepository;
        this.generators = generatorList.stream()
                .collect(Collectors.toMap(SummaryGeneratorTemplate::supports, Function.identity()));
        this.appProperties = appProperties;
    }

    @Scheduled(fixedDelayString = "${app.worker.poll-interval-ms:2000}")
    @Transactional
    public void pollAndProcess() {
        if (!appProperties.worker().enabled()) {
            return;
        }
        Instant now = Instant.now();
        List<Long> jobIds = summaryJobRepository.findEligibleJobIds(
                now,
                PageRequest.of(0, Math.max(1, appProperties.worker().batchSize()))
        );
        for (Long jobId : jobIds) {
            executeJob(jobId, now);
        }
    }

    @Transactional
    public boolean processSingleJob(Long jobId, Instant now) {
        return executeJob(jobId, now);
    }

    private boolean executeJob(Long jobId, Instant now) {
        Instant leaseUntil = now.plusSeconds(appProperties.worker().leaseSeconds());
        int claimed = summaryJobRepository.claimJob(jobId, workerId, now, leaseUntil);
        if (claimed == 0) {
            return false;
        }

        SummaryJob job = summaryJobRepository.findByIdWithOwner(jobId).orElse(null);
        if (job == null) {
            return false;
        }

        int attempt = job.getAttemptCount() + 1;
        job.setAttemptCount(attempt);

        try {
            SummaryGeneratorTemplate generator = generators.get(job.getDelivery());
            if (generator == null) {
                throw new IllegalStateException("No summary generator registered for " + job.getDelivery());
            }
            String fileKey = generator.generateAndDeliver(job);
            job.setFileKey(fileKey);
            job.setStatus(JobStatus.DONE);
            job.setLastError(null);
            job.setLockedBy(null);
            job.setLockedUntil(null);
            job.setFinishedAt(Instant.now());
            summaryJobRepository.save(job);
            return true;
        } catch (Exception ex) {
            log.warn("Summary job {} failed on attempt {}: {}", jobId, attempt, ex.getMessage());
            String errorMessage = truncate(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName(), 1000);
            job.setLastError(errorMessage);
            job.setLockedBy(null);
            job.setLockedUntil(null);

            int maxAttempts = appProperties.worker().maxAttempts();
            if (attempt >= maxAttempts) {
                job.setStatus(JobStatus.FAILED);
                job.setFinishedAt(Instant.now());
            } else {
                long backoffSeconds = calculateBackoffSeconds(attempt);
                job.setStatus(JobStatus.QUEUED);
                job.setNextAttemptAt(now.plusSeconds(backoffSeconds));
            }
            summaryJobRepository.save(job);
            return false;
        }
    }

    /**
     * Exponential backoff: attempt 1 -> 2s, attempt 2 -> 4s, attempt 3 -> 8s, attempt 4 -> 16s.
     */
    public long calculateBackoffSeconds(int attempt) {
        return 1L << Math.min(attempt, 10);
    }

    private String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
