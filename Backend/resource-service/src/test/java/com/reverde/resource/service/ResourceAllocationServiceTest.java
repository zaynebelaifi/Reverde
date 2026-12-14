package com.reverde.resource.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.reverde.resource.client.RecoveryProjectClient;
import com.reverde.resource.dto.AllocationDtos.AllocationRequest;
import com.reverde.resource.entity.Equipment;
import com.reverde.resource.entity.EquipmentCondition;
import com.reverde.resource.entity.ResourceAllocation;
import com.reverde.resource.entity.ResourceCategory;
import com.reverde.resource.event.ResourceEvents.ResourceAllocated;
import com.reverde.resource.exception.DependencyUnavailableException;
import com.reverde.resource.exception.InsufficientStockException;
import com.reverde.resource.exception.ResourceNotFoundException;
import com.reverde.resource.repository.EquipmentRepository;
import com.reverde.resource.repository.ResourceAllocationRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/** Unit tests of the allocation rules, with every dependency mocked. */
@ExtendWith(MockitoExtension.class)
class ResourceAllocationServiceTest {

    @Mock ResourceAllocationRepository allocations;
    @Mock EquipmentRepository equipment;
    @Mock EquipmentService equipmentService;
    @Mock RecoveryProjectClient recoveryProjects;
    @Mock ApplicationEventPublisher events;

    static final UUID PROJECT = UUID.fromString("3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11");
    static final UUID UNKNOWN_PROJECT = UUID.fromString("00000000-0000-0000-0000-000000000099");

    ResourceAllocationService service;
    Equipment pump;

    @BeforeEach
    void setUp() {
        service = new ResourceAllocationService(allocations, equipment, equipmentService, recoveryProjects, events);
        pump = new Equipment(new ResourceCategory("Fire suppression", null), "Pump", null, 5, 1,
                EquipmentCondition.GOOD, "Depot");
    }

    @Test
    void reservesStockSavesAllocationAndPublishesEvent() {
        when(equipment.findByIdForUpdate(18L)).thenReturn(Optional.of(pump));
        when(allocations.save(any(ResourceAllocation.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.allocate(new AllocationRequest(18L, PROJECT, 3, null, null));

        assertThat(pump.getQuantity()).isEqualTo(2);
        assertThat(response.quantity()).isEqualTo(3);
        assertThat(response.recoveryProjectId()).isEqualTo(PROJECT);
        verify(events).publishEvent(any(ResourceAllocated.class));
    }

    @Test
    void checksRecoveryProjectBeforeLockingTheEquipmentRow() {
        when(equipment.findByIdForUpdate(18L)).thenReturn(Optional.of(pump));
        when(allocations.save(any(ResourceAllocation.class))).thenAnswer(inv -> inv.getArgument(0));

        service.allocate(new AllocationRequest(18L, PROJECT, 1, null, null));

        InOrder order = inOrder(recoveryProjects, equipment);
        order.verify(recoveryProjects).assertProjectExists(PROJECT);
        order.verify(equipment).findByIdForUpdate(18L);
    }

    @Test
    void rejectsWhenStockIsInsufficient() {
        when(equipment.findByIdForUpdate(18L)).thenReturn(Optional.of(pump));

        assertThatThrownBy(() -> service.allocate(new AllocationRequest(18L, PROJECT, 6, null, null)))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(pump.getQuantity()).isEqualTo(5);
        verify(allocations, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void propagatesUnknownRecoveryProject() {
        doThrow(new ResourceNotFoundException("Recovery project", UNKNOWN_PROJECT)).when(recoveryProjects).assertProjectExists(UNKNOWN_PROJECT);

        assertThatThrownBy(() -> service.allocate(new AllocationRequest(18L, UNKNOWN_PROJECT, 1, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(equipment);
    }

    @Test
    void propagatesRecoveryServiceOutage() {
        doThrow(new DependencyUnavailableException("down", null)).when(recoveryProjects).assertProjectExists(PROJECT);

        assertThatThrownBy(() -> service.allocate(new AllocationRequest(18L, PROJECT, 1, null, null)))
                .isInstanceOf(DependencyUnavailableException.class);
    }
}
