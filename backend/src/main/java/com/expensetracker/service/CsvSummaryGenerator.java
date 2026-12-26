package com.expensetracker.service;

import com.expensetracker.dto.DashboardDtos.CategoryBreakdownItem;
import com.expensetracker.dto.DashboardDtos.TopExpenseItem;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.integration.FileStorageService;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class CsvSummaryGenerator extends SummaryGeneratorTemplate {

    private final FileStorageService fileStorageService;

    public CsvSummaryGenerator(SummaryCalculator summaryCalculator, FileStorageService fileStorageService) {
        super(summaryCalculator);
        this.fileStorageService = fileStorageService;
    }

    @Override
    public DeliveryMethod supports() {
        return DeliveryMethod.CSV;
    }

    @Override
    protected String deliver(SummaryJob job, SummaryData data) {
        StringBuilder csv = new StringBuilder();
        // Row 1: Period
        csv.append("Period,").append(data.periodFrom()).append(" to ").append(data.periodTo()).append("\n");
        // Row 2: Invoice line-item columns
        csv.append("Date,Main Category,Sub Category,Amount(INR)\n");

        for (TopExpenseItem exp : data.topExpenses()) {
            csv.append(exp.spentOn()).append(",")
               .append(escapeCsv(exp.mainCategoryName())).append(",")
               .append(escapeCsv(exp.subCategoryName())).append(",")
               .append(exp.amount().toPlainString()).append("\n");
        }

        // Category breakdown summary (count, total, share of total)
        csv.append("\nCategory Summary\n");
        csv.append("Category,Count,Total(INR),Share(%)\n");
        for (CategoryBreakdownItem item : data.categoryBreakdown()) {
            csv.append(escapeCsv(item.categoryName())).append(",")
               .append(item.expenseCount()).append(",")
               .append(item.totalAmount().toPlainString()).append(",")
               .append(item.percentageShare().toPlainString()).append("%\n");
        }

        // Top five expenses
        csv.append("\nTop Five Expenses\n");
        csv.append("Date,Main Category,Sub Category,Description,Amount(INR)\n");
        data.topExpenses().stream().limit(5).forEach(top ->
            csv.append(top.spentOn()).append(",")
               .append(escapeCsv(top.mainCategoryName())).append(",")
               .append(escapeCsv(top.subCategoryName())).append(",")
               .append(escapeCsv(top.description())).append(",")
               .append(top.amount().toPlainString()).append("\n")
        );

        // Final total row (invoice style)
        csv.append("\nTotal Expenses Count,").append(data.totalExpenses()).append("\n");
        csv.append("TOTAL,,,").append(data.totalSpending().toPlainString()).append("\n");

        String fileKey = "summary-" + job.getOwner().getId() + "-" + job.getId() + ".csv";
        fileStorageService.store(fileKey, csv.toString().getBytes(StandardCharsets.UTF_8));
        return fileKey;
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
