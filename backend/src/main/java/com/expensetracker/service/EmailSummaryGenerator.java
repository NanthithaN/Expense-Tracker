package com.expensetracker.service;

import com.expensetracker.dto.DashboardDtos.CategoryBreakdownItem;
import com.expensetracker.dto.DashboardDtos.TopExpenseItem;
import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.SummaryJob;
import com.expensetracker.integration.EmailService;
import org.springframework.stereotype.Component;

@Component
public class EmailSummaryGenerator extends SummaryGeneratorTemplate {

    private final EmailService emailService;

    public EmailSummaryGenerator(SummaryCalculator summaryCalculator, EmailService emailService) {
        super(summaryCalculator);
        this.emailService = emailService;
    }

    @Override
    public DeliveryMethod supports() {
        return DeliveryMethod.EMAIL;
    }

    @Override
    protected String deliver(SummaryJob job, SummaryData data) {
        String subject = "Expense Summary: " + data.periodFrom() + " to " + data.periodTo();
        StringBuilder text = new StringBuilder();
        text.append("Expense Summary (INR)\n")
            .append("Period: ").append(data.periodFrom()).append(" to ").append(data.periodTo()).append("\n")
            .append("Total Spending: INR ").append(data.totalSpending().toPlainString()).append("\n")
            .append("Total Expenses: ").append(data.totalExpenses()).append("\n\n")
            .append("Category Breakdown:\n");

        for (CategoryBreakdownItem item : data.categoryBreakdown()) {
            text.append("- ").append(item.categoryName())
                .append(" | Count: ").append(item.expenseCount())
                .append(" | Total: INR ").append(item.totalAmount().toPlainString())
                .append(" (").append(item.percentageShare().toPlainString()).append("%)\n");
        }

        text.append("\nTop Five Expenses:\n");
        data.topExpenses().stream().limit(5).forEach(top ->
            text.append("- ").append(top.spentOn()).append(" | ")
                .append(top.mainCategoryName()).append(" / ").append(top.subCategoryName()).append(" | ")
                .append(top.description()).append(" | INR ")
                .append(top.amount().toPlainString()).append("\n")
        );

        String html = "<pre style=\"font-family:monospace;\">" + escapeHtml(text.toString()) + "</pre>";
        emailService.sendSummaryEmail(job.getOwner().getEmail(), subject, html, text.toString());
        return null;
    }

    private String escapeHtml(String input) {
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
