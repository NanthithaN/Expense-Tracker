package com.expensetracker.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "category",
    uniqueConstraints = @UniqueConstraint(name = "uk_category_owner_name", columnNames = {"owner_id", "name"})
)
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 20)
    private String color;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Category parent;

    @Column(nullable = false, columnDefinition = "boolean not null default true")
    private boolean active = true;

    protected Category() {
    }

    public Category(User owner, String name, String color) {
        this.owner = owner;
        this.name = name;
        this.color = color;
        this.active = true;
    }

    public Long getId() { return id; }
    public User getOwner() { return owner; }
    public String getName() { return name; }
    public String getColor() { return color; }
    public Category getParent() { return parent; }
    public boolean isActive() { return active; }

    public void setName(String name) { this.name = name; }
    public void setColor(String color) { this.color = color; }
    public void setParent(Category parent) { this.parent = parent; }
    public void setActive(boolean active) { this.active = active; }
}
