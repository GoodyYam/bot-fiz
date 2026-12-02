package org.example.service.model;

public record ResourceSnapshot(
        double cpuPercent,
        double ramPercent,
        double diskPercent
) {}