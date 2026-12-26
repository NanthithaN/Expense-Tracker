package com.expensetracker.controller;

import com.expensetracker.entity.FinancialSetting;
import com.expensetracker.repository.FinancialSettingRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;

@RestController
@RequestMapping("/api/admin/income")
@PreAuthorize("hasRole('ADMIN')")
public class AdminIncomeController {

    public static final String TOTAL_INCOME_KEY = "TOTAL_INCOME";
    private final FinancialSettingRepository settingRepository;

    public AdminIncomeController(FinancialSettingRepository settingRepository) {
        this.settingRepository = settingRepository;
    }

    public record IncomeRequest(
            @NotNull(message = "Total income is required")
            @DecimalMin(value = "0.00", message = "Total income cannot be negative")
            @Digits(integer = 10, fraction = 2, message = "Maximum 2 decimal places allowed")
            BigDecimal totalIncome
    ) {}

    public record IncomeResponse(BigDecimal totalIncome) {}

    @GetMapping
    public ResponseEntity<IncomeResponse> getIncome() {
        BigDecimal income = settingRepository.findById(TOTAL_INCOME_KEY)
                .map(FinancialSetting::getAmount)
                .orElse(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        return ResponseEntity.ok(new IncomeResponse(income));
    }

    @PutMapping
    public ResponseEntity<IncomeResponse> updateIncome(@Valid @RequestBody IncomeRequest req) {
        BigDecimal normalized = req.totalIncome().setScale(2, RoundingMode.HALF_UP);
        FinancialSetting setting = settingRepository.findById(TOTAL_INCOME_KEY)
                .orElse(new FinancialSetting(TOTAL_INCOME_KEY, normalized));
        setting.setAmount(normalized);
        settingRepository.save(setting);
        return ResponseEntity.ok(new IncomeResponse(normalized));
    }
}
