package org.example.service;

import org.example.service.model.AlertConfig;
import org.example.service.model.AlertMetricType;
import org.example.service.model.ResourceSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public class AlertScheduler implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(AlertScheduler.class);

    private final AlertConfig config;
    private final Supplier<ResourceSnapshot> metricsSupplier;
    private final AlertNotifier notifier;
    private final Clock clock;
    private final Map<AlertMetricType, Instant> lastAlertTimes = new EnumMap<>(AlertMetricType.class);

    private ScheduledExecutorService executor;

    public AlertScheduler(
            AlertConfig config,
            Supplier<ResourceSnapshot> metricsSupplier,
            AlertNotifier notifier
    ) {
        this(config, metricsSupplier, notifier, Clock.systemUTC());
    }

    public AlertScheduler(
            AlertConfig config,
            Supplier<ResourceSnapshot> metricsSupplier,
            AlertNotifier notifier,
            Clock clock
    ) {
        this.config = config;
        this.metricsSupplier = metricsSupplier;
        this.notifier = notifier;
        this.clock = clock;
    }

    public synchronized void start() {
        if (executor != null && !executor.isShutdown()) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "alert-scheduler");
            t.setDaemon(true);
            return t;
        });
        long interval = config.getCheckIntervalSeconds();
        executor.scheduleAtFixedRate(this::safeCheckOnce, interval, interval, TimeUnit.SECONDS);
        log.info("AlertScheduler запущен (интервал: {} сек, cooldown: {} сек)", interval, config.getCooldownSeconds());
    }

    private void safeCheckOnce() {
        try {
            checkOnce();
        } catch (Exception e) {
            // Важно: неперехваченное исключение в scheduleAtFixedRate навсегда остановит планировщик
            log.error("Ошибка при фоновой проверке метрик", e);
        }
    }

    /**
     * Выполняет один цикл проверки порогов. Вынесено в public для юнит-тестов.
     */
    public synchronized void checkOnce() {
        if (!config.isEnabled()) {
            return;
        }

        ResourceSnapshot snapshot = metricsSupplier.get();
        Instant now = clock.instant();
        List<String> triggered = new ArrayList<>();

        checkMetric(AlertMetricType.CPU, snapshot.cpuPercent(), config.getCpuThreshold(), now, triggered);
        checkMetric(AlertMetricType.RAM, snapshot.ramPercent(), config.getRamThreshold(), now, triggered);
        checkMetric(AlertMetricType.DISK, snapshot.diskPercent(), config.getDiskThreshold(), now, triggered);

        if (!triggered.isEmpty()) {
            String message = "🚨 *ALERT: Превышены пороги нагрузки*\n\n" + String.join("\n", triggered);
            log.warn("Сработали алерты: {}", triggered);
            notifier.notifyAdmins(message);
        }
    }

    private void checkMetric(
            AlertMetricType type,
            double currentValue,
            double threshold,
            Instant now,
            List<String> triggered
    ) {
        if (Double.isNaN(currentValue) || currentValue < threshold) {
            return;
        }

        Instant lastTime = lastAlertTimes.get(type);
        long cooldownSec = config.getCooldownSeconds();
        if (lastTime != null && Duration.between(lastTime, now).getSeconds() < cooldownSec) {
            return; // Подавляем повторный алерт, пока не прошёл cooldown
        }

        lastAlertTimes.put(type, now);
        triggered.add(String.format(
                Locale.US,
                "• %s: %.1f%% (порог %.1f%%)",
                type.getDisplayName(), currentValue, threshold
        ));
    }

    public AlertConfig getConfig() {
        return config;
    }

    @Override
    public synchronized void close() {
        if (executor != null) {
            executor.shutdownNow();
            log.info("AlertScheduler остановлен");
        }
    }
}