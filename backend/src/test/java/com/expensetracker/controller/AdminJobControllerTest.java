
package com.expensetracker.controller;

import com.expensetracker.entity.JobStatus;
import com.expensetracker.service.AdminJobService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminJobControllerTest {

    @Mock
    private AdminJobService adminJobService;

    @InjectMocks
    private AdminJobController controller;

    @Test
    void testListJobsWithoutStatus() {

        when(adminJobService.listJobs(null)).thenReturn(List.of());

        var response = controller.list(null);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(adminJobService).listJobs(null);
    }

    @Test
    void testListJobsWithStatus() {

        when(adminJobService.listJobs(JobStatus.FAILED))
                .thenReturn(List.of());

        var response = controller.list(JobStatus.FAILED);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());

        verify(adminJobService).listJobs(JobStatus.FAILED);
    }

    @Test
    void testGetJobById() {

        var response = controller.getById(1L);

        assertEquals(200, response.getStatusCode().value());

        verify(adminJobService).getJob(1L);
    }

    @Test
    void testRetryJob() {

        var response = controller.retry(1L);

        assertEquals(200, response.getStatusCode().value());

        verify(adminJobService).retryJob(1L);
    }

    @Test
    void testGetJobPropagatesException() {

        when(adminJobService.getJob(99L))
                .thenThrow(new RuntimeException("Job not found"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> controller.getById(99L)
        );

        assertEquals("Job not found", exception.getMessage());
    }
}
