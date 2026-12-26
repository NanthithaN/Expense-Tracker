package com.expensetracker.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "rule")
public class Rule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 500)
    private String keyword;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false)
    private boolean active = true;

    protected Rule() {
    }

    public Rule(User owner, String keyword, Category category, boolean active) {
        this.owner = owner;
        this.keyword = keyword;
        this.category = category;
        this.active = active;
    }

    public Long getId() { return id; }
    public User getOwner() { return owner; }
    public String getKeyword() { return keyword; }
    public Category getCategory() { return category; }
    public boolean isActive() { return active; }

    public void setKeyword(String keyword) { this.keyword = keyword; }
    public void setCategory(Category category) { this.category = category; }
    public void setActive(boolean active) { this.active = active; }
}
