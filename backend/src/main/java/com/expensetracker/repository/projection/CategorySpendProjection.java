package com.expensetracker.repository.projection;

import java.math.BigDecimal;

public interface CategorySpendProjection {
    Long getCategoryId();
    String getCategoryName();
    String getCategoryColor();
    BigDecimal getTotalAmount();
    Long getExpenseCount();
}
