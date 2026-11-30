package com.reverde.resource.entity;

/** Physical state of an equipment item. Only usable conditions can be allocated. */
public enum EquipmentCondition {
    NEW, GOOD, FAIR, NEEDS_REPAIR, OUT_OF_SERVICE;

    public boolean isAllocatable() {
        return this == NEW || this == GOOD || this == FAIR;
    }
}
