
package com.expensetracker.entity;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class SummaryJobTest {

    private SummaryJob createEmptySummaryJob() throws Exception {
        Constructor<SummaryJob> constructor =
                SummaryJob.class.getDeclaredConstructor();

        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    @Test
    void constructorAndGettersTest() {
        User owner = new User(
                "User", "user@gmail.com", "pass", Role.USER
        );

        SummaryJob job = new SummaryJob(
                owner,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 27),
                DeliveryMethod.CSV
        );

        assertNull(job.getId());
        assertEquals(owner, job.getOwner());
        assertEquals(LocalDate.of(2026, 12, 1), job.getPeriodFrom());
        assertEquals(LocalDate.of(2026, 12, 27), job.getPeriodTo());
        assertEquals(DeliveryMethod.CSV, job.getDelivery());
        assertEquals(JobStatus.QUEUED, job.getStatus());
        assertEquals(0, job.getAttemptCount());
        assertNotNull(job.getNextAttemptAt());
        assertNotNull(job.getCreatedAt());
        assertNull(job.getFileKey());
        assertNull(job.getLastError());
        assertNull(job.getErrorHistory());
        assertNull(job.getLockedUntil());
        assertNull(job.getLockedBy());
        assertNull(job.getFinishedAt());
    }

    @Test
    void protectedConstructorTest() throws Exception {
        SummaryJob job = createEmptySummaryJob();

        assertNotNull(job);
        assertNull(job.getCreatedAt());
        assertNull(job.getNextAttemptAt());
    }

    @Test
    void settersTest() {
        User owner = new User(
                "User", "user@gmail.com", "pass", Role.USER
        );

        SummaryJob job = new SummaryJob(
                owner, LocalDate.now(),
                LocalDate.now(), DeliveryMethod.EMAIL
        );

        Instant now = Instant.now();

        job.setStatus(JobStatus.PROCESSING);
        job.setFileKey("summary.csv");
        job.setLastError("Error");
        job.setErrorHistory("Previous error");
        job.setAttemptCount(3);
        job.setNextAttemptAt(now);
        job.setLockedUntil(now);
        job.setLockedBy("worker-1");
        job.setFinishedAt(now);

        assertEquals(JobStatus.PROCESSING, job.getStatus());
        assertEquals("summary.csv", job.getFileKey());
        assertEquals("Error", job.getLastError());
        assertEquals("Previous error", job.getErrorHistory());
        assertEquals(3, job.getAttemptCount());
        assertEquals(now, job.getNextAttemptAt());
        assertEquals(now, job.getLockedUntil());
        assertEquals("worker-1", job.getLockedBy());
        assertEquals(now, job.getFinishedAt());
    }

    @Test
    void onCreateSetsDefaultTimestampsTest() throws Exception {
        SummaryJob job = createEmptySummaryJob();

        job.onCreate();

        assertNotNull(job.getCreatedAt());
        assertNotNull(job.getNextAttemptAt());
    }

    @Test
    void onCreatePreservesExistingTimestampsTest() throws Exception {
        SummaryJob job = createEmptySummaryJob();

        Instant existingTime =
                Instant.parse("2026-01-01T10:00:00Z");

        Field createdAtField =
                SummaryJob.class.getDeclaredField("createdAt");

        Field nextAttemptAtField =
                SummaryJob.class.getDeclaredField("nextAttemptAt");

        createdAtField.setAccessible(true);
        nextAttemptAtField.setAccessible(true);

        createdAtField.set(job, existingTime);
        nextAttemptAtField.set(job, existingTime);

        job.onCreate();

        assertEquals(existingTime, job.getCreatedAt());
        assertEquals(existingTime, job.getNextAttemptAt());
    }
}
