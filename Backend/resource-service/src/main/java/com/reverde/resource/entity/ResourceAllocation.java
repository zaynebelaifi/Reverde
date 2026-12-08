package com.reverde.resource.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Assigns a quantity of one equipment item, optionally to a recovery project.
 * {@code recoveryProjectId} is a cross-service reference to RecoveryProject.id, owned by recovery-service:
 * it is stored as a plain ID, never as a database foreign key.
 */
@Entity
@Table(name = "resource_allocation")
public class ResourceAllocation extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Column(name = "recovery_project_id")
    private UUID recoveryProjectId;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "allocated_on", nullable = false)
    private LocalDate allocatedOn;

    @Column(name = "returned_on")
    private LocalDate returnedOn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AllocationStatus status;

    @Column(length = 500)
    private String notes;

    protected ResourceAllocation() { }

    public ResourceAllocation(Equipment equipment, UUID recoveryProjectId, Integer quantity,
                              LocalDate allocatedOn, String notes) {
        this.equipment = equipment;
        this.recoveryProjectId = recoveryProjectId;
        this.quantity = quantity;
        this.allocatedOn = allocatedOn;
        this.notes = notes;
        this.status = AllocationStatus.ACTIVE;
    }

    public boolean isActive() {
        return status == AllocationStatus.ACTIVE;
    }

    public void markReturned(LocalDate date) {
        this.status = AllocationStatus.RETURNED;
        this.returnedOn = date;
    }

    public void markCancelled() {
        this.status = AllocationStatus.CANCELLED;
    }

    public Long getId() { return id; }
    public Equipment getEquipment() { return equipment; }
    public UUID getRecoveryProjectId() { return recoveryProjectId; }
    public void setRecoveryProjectId(UUID recoveryProjectId) { this.recoveryProjectId = recoveryProjectId; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public LocalDate getAllocatedOn() { return allocatedOn; }
    public void setAllocatedOn(LocalDate allocatedOn) { this.allocatedOn = allocatedOn; }
    public LocalDate getReturnedOn() { return returnedOn; }
    public AllocationStatus getStatus() { return status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
