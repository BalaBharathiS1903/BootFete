package com.bhc.bootfeet.entity;

public enum RegistrationStatus {
    PENDING,
    CONFIRMED,
    REJECTED,
    CANCELLED;

    public boolean consumesSlot() {
        return this != REJECTED && this != CANCELLED;
    }
}
