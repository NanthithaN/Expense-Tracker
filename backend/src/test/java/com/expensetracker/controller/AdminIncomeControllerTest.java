package com.expensetracker.controller;

import com.expensetracker.entity.FinancialSetting;
import com.expensetracker.repository.FinancialSettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminIncomeControllerTest {

    @Mock private FinancialSettingRepository settingRepository;
    @InjectMocks private AdminIncomeController controller;

    @Test
    void getAndUpdateIncomeWork() {
        when(settingRepository.findById(AdminIncomeController.TOTAL_INCOME_KEY)).thenReturn(Optional.empty());
        assertEquals(new BigDecimal("0.00"), controller.getIncome().getBody().totalIncome());

        when(settingRepository.findById(AdminIncomeController.TOTAL_INCOME_KEY))
                .thenReturn(Optional.of(new FinancialSetting(AdminIncomeController.TOTAL_INCOME_KEY, new BigDecimal("50000.00"))));
        assertEquals(new BigDecimal("50000.00"), controller.getIncome().getBody().totalIncome());

        var res = controller.updateIncome(new AdminIncomeController.IncomeRequest(new BigDecimal("90000.00")));
        assertEquals(new BigDecimal("90000.00"), res.getBody().totalIncome());
        verify(settingRepository).save(any(FinancialSetting.class));
    }
}
