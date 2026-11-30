package com.reverde.resource.entity;

import jakarta.persistence.*;

/**
 * An inventory item. {@code quantity} is the number of units currently available in stock:
 * allocating units reserves (removes) them, returning or cancelling an allocation releases them.
 */
@Entity
@Table(name = "equipment")
public class Equipment extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private ResourceCategory category;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "minimum_stock", nullable = false)
    private Integer minimumStock;

    @Enumerated(EnumType.STRING)
    @Column(name = "equipment_condition", nullable = false, length = 30)
    private EquipmentCondition condition;

    @Column(length = 150)
    private String location;

    /** Optimistic locking: protects stock updates against concurrent modifications. */
    @Version
    private Long version;

    protected Equipment() { }

    public Equipment(ResourceCategory category, String name, String description, Integer quantity,
                     Integer minimumStock, EquipmentCondition condition, String location) {
        this.category = category;
        this.name = name;
        this.description = description;
        this.quantity = quantity;
        this.minimumStock = minimumStock;
        this.condition = condition;
        this.location = location;
    }

    public boolean hasAvailable(int units) {
        return quantity >= units;
    }

    /** Removes units from the available stock. Callers must check availability first. */
    public void reserve(int units) {
        this.quantity -= units;
    }

    /** Puts units back into the available stock. */
    public void release(int units) {
        this.quantity += units;
    }

    public boolean isLowStock() {
        return quantity <= minimumStock;
    }

    public Long getId() { return id; }
    public ResourceCategory getCategory() { return category; }
    public void setCategory(ResourceCategory category) { this.category = category; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public Integer getMinimumStock() { return minimumStock; }
    public void setMinimumStock(Integer minimumStock) { this.minimumStock = minimumStock; }
    public EquipmentCondition getCondition() { return condition; }
    public void setCondition(EquipmentCondition condition) { this.condition = condition; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Long getVersion() { return version; }
}
