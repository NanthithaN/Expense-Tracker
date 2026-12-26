package com.expensetracker.controller;

import com.expensetracker.dto.DashboardDtos.DashboardSummaryResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.SummaryCalculator;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final SummaryCalculator summaryCalculator;
    private final UserRepository userRepository;

    public DashboardController(SummaryCalculator summaryCalculator, UserRepository userRepository) {
        this.summaryCalculator = summaryCalculator;
        this.userRepository = userRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<DashboardSummaryResponse> getDashboard(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        LocalDate end = toDate != null ? toDate : LocalDate.now();
        LocalDate start = fromDate != null ? fromDate : end.withDayOfMonth(1);
        if (start.isAfter(end)) {
            throw new BadRequestException("fromDate must be on or before toDate");
        }
        if (principal.getRole() == Role.ADMIN) {
            return ResponseEntity.ok(summaryCalculator.toGlobalDashboardResponse(start, end));
        }
        User user = userRepository.findById(principal.getId()).orElse(null);
        if (user != null && user.getAssignedCategory() != null) {
            Category cat = user.getAssignedCategory();
            return ResponseEntity.ok(summaryCalculator.toCategoryDashboardResponse(cat.getId(), cat.getName(), start, end));
        }
        return ResponseEntity.ok(summaryCalculator.toDashboardResponse(principal.getId(), start, end));
    }
}
