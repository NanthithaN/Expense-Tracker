
package com.expensetracker.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JobStatusTest {

    @Test
    void enumValuesTest() {
        assertEquals(4, JobStatus.values().length);

        assertEquals(JobStatus.QUEUED, JobStatus.valueOf("QUEUED"));
        assertEquals(JobStatus.PROCESSING, JobStatus.valueOf("PROCESSING"));
        assertEquals(JobStatus.DONE, JobStatus.valueOf("DONE"));
        assertEquals(JobStatus.FAILED, JobStatus.valueOf("FAILED"));
    }
}
