package com.expensetracker.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Expense entity with EXACTLY two explicitly configured query indexes:
 * 1. (owner_id, spent_on) - supports filtering/sorting by date and cursor pagination
 * 2. (owner_id, category_id) - supports filtering by category and category-wise summaries
 */
@Entity
@Table(
    name = "expense",
    indexes = {
        @Index(name = "idx_expense_owner_spent_on", columnList = "owner_id, spent_on"),
        @Index(name = "idx_expense_owner_category", columnList = "owner_id, category_id")
    }
)
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 255)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "spent_on", nullable = false)
    private LocalDate spentOn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(name = "set_by", nullable = false, length = 10)
    private CategorySource setBy = CategorySource.USER;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id")
    private Rule rule;

    @Column(nullable = false)
    private boolean approved = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Expense() {
    }

    public Expense(User owner, String description, BigDecimal amount, LocalDate spentOn,
                   Category category, CategorySource setBy, Rule rule) {
        this.owner = owner;
        this.description = description;
        this.amount = amount;
        this.currency = "INR";
        this.spentOn = spentOn;
        this.category = category;
        this.setBy = setBy;
        this.rule = rule;
        this.createdAt = Instant.now();
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.currency == null) {
            this.currency = "INR";
        }
    }

    public Long getId() { return id; }
    public User getOwner() { return owner; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public LocalDate getSpentOn() { return spentOn; }
    public Category getCategory() { return category; }
    public CategorySource getSetBy() { return setBy; }
    public Rule getRule() { return rule; }
    public boolean isApproved() { return approved; }
    public Instant getCreatedAt() { return createdAt; }

    public void setDescription(String description) { this.description = description; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public void setSpentOn(LocalDate spentOn) { this.spentOn = spentOn; }
    public void setCategory(Category category) { this.category = category; }
    public void setSetBy(CategorySource setBy) { this.setBy = setBy; }
    public void setRule(Rule rule) { this.rule = rule; }
    public void setApproved(boolean approved) { this.approved = approved; }
}
