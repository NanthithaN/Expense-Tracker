package com.expensetracker.controller;

import com.expensetracker.dto.AdminJobDtos.AdminJobResponse;
import com.expensetracker.entity.JobStatus;
import com.expensetracker.service.AdminJobService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/jobs")
@PreAuthorize("hasRole('ADMIN')")
public class AdminJobController {

    private final AdminJobService adminJobService;

    public AdminJobController(AdminJobService adminJobService) {
        this.adminJobService = adminJobService;
    }

    @GetMapping
    public ResponseEntity<List<AdminJobResponse>> list(@RequestParam(required = false) JobStatus status) {
        return ResponseEntity.ok(adminJobService.listJobs(status));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminJobResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(adminJobService.getJob(id));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<AdminJobResponse> retry(@PathVariable Long id) {
        return ResponseEntity.ok(adminJobService.retryJob(id));
    }
}
