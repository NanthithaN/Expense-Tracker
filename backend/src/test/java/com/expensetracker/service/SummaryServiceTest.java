package com.expensetracker.service;

import com.expensetracker.dto.SummaryDtos.SummaryCreateRequest;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ForbiddenAccessException;
import com.expensetracker.integration.FileStorageService;
import com.expensetracker.repository.SummaryJobRepository;
import com.expensetracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SummaryServiceTest {

    @Mock private SummaryJobRepository summaryJobRepository;
    @Mock private UserRepository userRepository;
    @Mock private FileStorageService fileStorageService;
    @InjectMocks private SummaryService service;

    @Test
    void enqueueAndDownloadGuardsWork() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 26);

        assertThrows(BadRequestException.class,
                () -> service.enqueue(1L, new SummaryCreateRequest(to, from, DeliveryMethod.CSV)));

        User owner = new User("A", "a@t.com", "pw", Role.USER);
        ReflectionTestUtils.setField(owner, "id", 1L);
        SummaryJob job = new SummaryJob(owner, from, to, DeliveryMethod.CSV);
        when(userRepository.getReferenceById(1L)).thenReturn(owner);
        when(summaryJobRepository.save(any())).thenReturn(job);
        assertEquals(JobStatus.QUEUED, service.enqueue(1L, new SummaryCreateRequest(from, to, DeliveryMethod.CSV)).status());

        when(summaryJobRepository.findByIdWithOwner(1L)).thenReturn(Optional.of(job));
        assertThrows(ForbiddenAccessException.class, () -> service.downloadCsv(2L, 1L));
        assertThrows(ConflictException.class, () -> service.downloadCsv(1L, 1L));

        job.setStatus(JobStatus.DONE);
        job.setFileKey("summary-1-1.csv");
        when(fileStorageService.load("summary-1-1.csv")).thenReturn(new byte[]{1, 2, 3});
        assertArrayEquals(new byte[]{1, 2, 3}, service.downloadCsv(1L, 1L));
    }
}
