package org.example.service.model;

public class AlertConfig {
    private volatile boolean enabled;
    private volatile double cpuThreshold;
    private volatile double ramThreshold;
    private volatile double diskThreshold;
    private volatile long checkIntervalSeconds;
    private volatile long cooldownSeconds;

    public AlertConfig(
            boolean enabled,
            double cpuThreshold,
            double ramThreshold,
            double diskThreshold,
            long checkIntervalSeconds,
            long cooldownSeconds
    ) {
        this.enabled = enabled;
        setCpuThreshold(cpuThreshold);
        setRamThreshold(ramThreshold);
        setDiskThreshold(diskThreshold);
        if (checkIntervalSeconds <= 0) {
            throw new IllegalArgumentException("Интервал опроса должен быть > 0 сек");
        }
        this.checkIntervalSeconds = checkIntervalSeconds;
        setCooldownSeconds(cooldownSeconds);
    }

    public static AlertConfig defaults() {
        return new AlertConfig(true, 85.0, 85.0, 90.0, 30, 300);
    }

    private static void validatePercent(double value, String name) {
        if (Double.isNaN(value) || value < 1.0 || value > 100.0) {
            throw new IllegalArgumentException(name + " должен быть в диапазоне 1–100%");
        }
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public double getCpuThreshold() { return cpuThreshold; }
    public void setCpuThreshold(double cpuThreshold) {
        validatePercent(cpuThreshold, "Порог CPU");
        this.cpuThreshold = cpuThreshold;
    }

    public double getRamThreshold() { return ramThreshold; }
    public void setRamThreshold(double ramThreshold) {
        validatePercent(ramThreshold, "Порог RAM");
        this.ramThreshold = ramThreshold;
    }

    public double getDiskThreshold() { return diskThreshold; }
    public void setDiskThreshold(double diskThreshold) {
        validatePercent(diskThreshold, "Порог Disk");
        this.diskThreshold = diskThreshold;
    }

    public long getCheckIntervalSeconds() { return checkIntervalSeconds; }

    public long getCooldownSeconds() { return cooldownSeconds; }
    public void setCooldownSeconds(long cooldownSeconds) {
        if (cooldownSeconds < 0) {
            throw new IllegalArgumentException("Cooldown не может быть отрицательным");
        }
        this.cooldownSeconds = cooldownSeconds;
    }
}