package com.expensetracker.controller;

import com.expensetracker.dto.ExpenseDtos.CursorPageResponse;
import com.expensetracker.dto.ExpenseDtos.ExpenseRequest;
import com.expensetracker.dto.ExpenseDtos.ExpenseResponse;
import com.expensetracker.entity.Role;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.ExpenseService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> create(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody ExpenseRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(expenseService.create(principal.getId(), request));
    }

    @GetMapping
    public ResponseEntity<CursorPageResponse<ExpenseResponse>> list(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String userName,
            @RequestParam(required = false) Boolean approved,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) Integer size
    ) {
        boolean isAdmin = principal.getRole() == Role.ADMIN;
        return ResponseEntity.ok(expenseService.list(
                principal.getId(), isAdmin, fromDate, toDate, categoryId, userName, isAdmin ? approved : null,
                minAmount, maxAmount, search, cursor, size
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ExpenseResponse> getById(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(expenseService.getById(principal.getId(), id, principal.getRole() == Role.ADMIN));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ExpenseResponse> update(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id,
            @Valid @RequestBody ExpenseRequest request
    ) {
        return ResponseEntity.ok(expenseService.update(principal.getId(), id, request, principal.getRole() == Role.ADMIN));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id
    ) {
        expenseService.delete(principal.getId(), id, principal.getRole() == Role.ADMIN);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ExpenseResponse> setApproved(
            @PathVariable Long id,
            @RequestParam boolean approved
    ) {
        return ResponseEntity.ok(expenseService.setApproved(id, approved));
    }
}
