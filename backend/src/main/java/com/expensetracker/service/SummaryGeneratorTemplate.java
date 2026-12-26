package com.expensetracker.service;

import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.SummaryJob;

/**
 * Template Method pattern for summary generation so the shared calculation flow
 * is reused identically across EMAIL and CSV delivery methods.
 */
public abstract class SummaryGeneratorTemplate {

    private final SummaryCalculator summaryCalculator;

    protected SummaryGeneratorTemplate(SummaryCalculator summaryCalculator) {
        this.summaryCalculator = summaryCalculator;
    }

    public abstract DeliveryMethod supports();

    /**
     * Template method defining the fixed generation pipeline.
     *
     * @return optional file key (for CSV) or null (for EMAIL)
     */
    public final String generateAndDeliver(SummaryJob job) {
        SummaryData data = job.getOwner().getRole() == Role.ADMIN
                ? summaryCalculator.calculateGlobal(job.getPeriodFrom(), job.getPeriodTo())
                : summaryCalculator.calculate(
                        job.getOwner().getId(),
                        job.getPeriodFrom(),
                        job.getPeriodTo()
                );
        return deliver(job, data);
    }

    protected abstract String deliver(SummaryJob job, SummaryData data);
}
