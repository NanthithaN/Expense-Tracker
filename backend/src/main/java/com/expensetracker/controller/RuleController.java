package com.expensetracker.controller;

import com.expensetracker.dto.RuleDtos.RuleRequest;
import com.expensetracker.dto.RuleDtos.RuleResponse;
import com.expensetracker.dto.RuleDtos.RuleTestRequest;
import com.expensetracker.dto.RuleDtos.RuleTestResponse;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.RuleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rules")
public class RuleController {

    private final RuleService ruleService;

    public RuleController(RuleService ruleService) {
        this.ruleService = ruleService;
    }

    @GetMapping
    public ResponseEntity<List<RuleResponse>> list(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(ruleService.list(principal.getId()));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RuleResponse> create(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody RuleRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ruleService.create(principal.getId(), request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RuleResponse> update(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id,
            @Valid @RequestBody RuleRequest request
    ) {
        return ResponseEntity.ok(ruleService.update(principal.getId(), id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id
    ) {
        ruleService.delete(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/test")
    public ResponseEntity<RuleTestResponse> testRule(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody RuleTestRequest request
    ) {
        return ResponseEntity.ok(ruleService.testRule(principal.getId(), request));
    }
}
