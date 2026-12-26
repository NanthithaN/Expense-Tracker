package com.expensetracker.controller;

import com.expensetracker.dto.SummaryDtos.SummaryCreateRequest;
import com.expensetracker.dto.SummaryDtos.SummaryJobResponse;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.SummaryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/summaries")
public class SummaryController {

    private final SummaryService summaryService;

    public SummaryController(SummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @PostMapping
    public ResponseEntity<SummaryJobResponse> create(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody SummaryCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(summaryService.enqueue(principal.getId(), request));
    }

    @GetMapping
    public ResponseEntity<List<SummaryJobResponse>> list(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(summaryService.list(principal.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SummaryJobResponse> getById(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(summaryService.getById(principal.getId(), id));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id
    ) {
        byte[] content = summaryService.downloadCsv(principal.getId(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=summary-" + id + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(content);
    }
}
