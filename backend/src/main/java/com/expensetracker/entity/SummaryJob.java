package com.expensetracker.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "summary_job")
public class SummaryJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(name = "period_from", nullable = false)
    private LocalDate periodFrom;

    @Column(name = "period_to", nullable = false)
    private LocalDate periodTo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DeliveryMethod delivery;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JobStatus status;

    @Column(name = "file_key", length = 255)
    private String fileKey;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "error_history", length = 4000)
    private String errorHistory;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "locked_by", length = 120)
    private String lockedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected SummaryJob() {
    }

    public SummaryJob(User owner, LocalDate periodFrom, LocalDate periodTo, DeliveryMethod delivery) {
        this.owner = owner;
        this.periodFrom = periodFrom;
        this.periodTo = periodTo;
        this.delivery = delivery;
        this.status = JobStatus.QUEUED;
        this.attemptCount = 0;
        this.nextAttemptAt = Instant.now();
        this.createdAt = Instant.now();
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.nextAttemptAt == null) {
            this.nextAttemptAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public User getOwner() { return owner; }
    public LocalDate getPeriodFrom() { return periodFrom; }
    public LocalDate getPeriodTo() { return periodTo; }
    public DeliveryMethod getDelivery() { return delivery; }
    public JobStatus getStatus() { return status; }
    public String getFileKey() { return fileKey; }
    public String getLastError() { return lastError; }
    public String getErrorHistory() { return errorHistory; }
    public int getAttemptCount() { return attemptCount; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getLockedUntil() { return lockedUntil; }
    public String getLockedBy() { return lockedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getFinishedAt() { return finishedAt; }

    public void setStatus(JobStatus status) { this.status = status; }
    public void setFileKey(String fileKey) { this.fileKey = fileKey; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public void setErrorHistory(String errorHistory) { this.errorHistory = errorHistory; }
    public void setAttemptCount(int attemptCount) { this.attemptCount = attemptCount; }
    public void setNextAttemptAt(Instant nextAttemptAt) { this.nextAttemptAt = nextAttemptAt; }
    public void setLockedUntil(Instant lockedUntil) { this.lockedUntil = lockedUntil; }
    public void setLockedBy(String lockedBy) { this.lockedBy = lockedBy; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
}
