package com.expensetracker.repository;

import com.expensetracker.entity.FinancialSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinancialSettingRepository extends JpaRepository<FinancialSetting, String> {
}
