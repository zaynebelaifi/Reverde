package com.reverde.resource.entity;

/** Life cycle of an allocation: ACTIVE reserves stock, RETURNED and CANCELLED release it. */
public enum AllocationStatus {
    ACTIVE, RETURNED, CANCELLED
}
