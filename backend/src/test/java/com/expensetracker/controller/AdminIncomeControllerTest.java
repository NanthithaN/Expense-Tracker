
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminIncomeControllerTest {

    @Mock
    private FinancialSettingRepository settingRepository;

    @InjectMocks
    private AdminIncomeController controller;

    @Test
    void testGetIncomeWhenSettingExists() {

        FinancialSetting setting = new FinancialSetting(
                AdminIncomeController.TOTAL_INCOME_KEY,
                new BigDecimal("50000.456")
        );

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY
        )).thenReturn(Optional.of(setting));

        var response = controller.getIncome();

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                new BigDecimal("50000.46"),
                response.getBody().totalIncome()
        );

        verify(settingRepository).findById(
                AdminIncomeController.TOTAL_INCOME_KEY
        );
    }

    @Test
    void testGetIncomeWhenSettingDoesNotExist() {

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY
        )).thenReturn(Optional.empty());

        var response = controller.getIncome();

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                new BigDecimal("0.00"),
                response.getBody().totalIncome()
        );
    }

    @Test
    void testUpdateIncomeWhenSettingDoesNotExist() {

        BigDecimal amount = new BigDecimal("45000.456");

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY
        )).thenReturn(Optional.empty());

        var response = controller.updateIncome(
                new AdminIncomeController.IncomeRequest(amount)
        );

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                new BigDecimal("45000.46"),
                response.getBody().totalIncome()
        );

        verify(settingRepository).save(argThat(setting ->
                setting.getSettingKey().equals(
                        AdminIncomeController.TOTAL_INCOME_KEY
                )
                && setting.getAmount().equals(
                        new BigDecimal("45000.46")
                )
        ));
    }

    @Test
    void testUpdateIncomeWhenSettingAlreadyExists() {

        FinancialSetting setting = new FinancialSetting(
                AdminIncomeController.TOTAL_INCOME_KEY,
                new BigDecimal("10000.00")
        );

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY
        )).thenReturn(Optional.of(setting));

        var response = controller.updateIncome(
                new AdminIncomeController.IncomeRequest(
                        new BigDecimal("25000.00")
                )
        );

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                new BigDecimal("25000.00"),
                response.getBody().totalIncome()
        );

        assertEquals(
                new BigDecimal("25000.00"),
                setting.getAmount()
        );

        verify(settingRepository).save(setting);
    }

    @Test
    void testUpdateIncomeWithHalfUpRounding() {

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY
        )).thenReturn(Optional.empty());

        var response = controller.updateIncome(
                new AdminIncomeController.IncomeRequest(
                        new BigDecimal("100.125")
                )
        );

        assertEquals(
                new BigDecimal("100.13"),
                response.getBody().totalIncome()
        );
    }

    @Test
    void testUpdateIncomeWithZero() {

        when(settingRepository.findById(
                AdminIncomeController.TOTAL_INCOME_KEY
        )).thenReturn(Optional.empty());

        var response = controller.updateIncome(
                new AdminIncomeController.IncomeRequest(BigDecimal.ZERO)
        );

        assertEquals(
                new BigDecimal("0.00"),
                response.getBody().totalIncome()
        );
    }
}
