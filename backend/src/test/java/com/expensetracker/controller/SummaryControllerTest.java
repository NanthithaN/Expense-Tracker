
package com.expensetracker.controller;

import com.expensetracker.dto.SummaryDtos.SummaryCreateRequest;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.SummaryService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SummaryControllerTest {

    @Mock
    private SummaryService summaryService;

    @InjectMocks
    private SummaryController controller;

    private CustomUserDetails principal() {

        User user = new User("Test", "test@gmail.com", "password", Role.USER);

        ReflectionTestUtils.setField(user, "id", 1L);

        return new CustomUserDetails(user);
    }

    @Test
    void testCreateSummary() {

        SummaryCreateRequest request = new SummaryCreateRequest(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 27),
                DeliveryMethod.CSV
        );

        var response = controller.create(principal(), request);

        assertEquals(202, response.getStatusCode().value());

        verify(summaryService).enqueue(1L, request);
    }

    @Test
    void testListSummaries() {

        when(summaryService.list(1L)).thenReturn(List.of());

        var response = controller.list(principal());

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(summaryService).list(1L);
    }

    @Test
    void testGetSummaryById() {

        var response = controller.getById(principal(), 10L);

        assertEquals(200, response.getStatusCode().value());

        verify(summaryService).getById(1L, 10L);
    }

    @Test
    void testDownloadSummaryCsv() {

        byte[] csvContent = "Date,Amount\n2026-12-27,100.00"
                .getBytes();

        when(summaryService.downloadCsv(1L, 10L))
                .thenReturn(csvContent);

        var response = controller.download(principal(), 10L);

        assertEquals(200, response.getStatusCode().value());

        assertArrayEquals(csvContent, response.getBody());

        assertEquals(
                "attachment; filename=summary-10.csv",
                response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)
        );

        assertEquals(
                MediaType.parseMediaType("text/csv"),
                response.getHeaders().getContentType()
        );

        verify(summaryService).downloadCsv(1L, 10L);
    }

    @Test
    void testDownloadEmptyCsv() {

        when(summaryService.downloadCsv(1L, 10L))
                .thenReturn(new byte[0]);

        var response = controller.download(principal(), 10L);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(0, response.getBody().length);
    }

    @Test
    void testDownloadPropagatesException() {

        when(summaryService.downloadCsv(1L, 99L))
                .thenThrow(new RuntimeException("Summary not ready"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> controller.download(principal(), 99L)
        );

        assertEquals("Summary not ready", exception.getMessage());
    }
}
