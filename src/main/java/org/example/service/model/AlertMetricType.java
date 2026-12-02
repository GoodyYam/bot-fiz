package org.example.service.model;

public enum AlertMetricType {
    CPU("CPU"),
    RAM("RAM"),
    DISK("Disk");

    private final String displayName;

    AlertMetricType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}