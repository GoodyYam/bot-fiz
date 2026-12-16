package org.example.service;

import org.example.service.model.AlertConfig;
import org.example.service.model.ResourceSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AlertSchedulerTest {

    private AlertConfig config;
    private List<String> sentMessages;
    private MutableClock clock;
    private ResourceSnapshot currentSnapshot;
    private AlertScheduler scheduler;

    @BeforeEach
    void setUp() {
        config = AlertConfig.defaults();
        sentMessages = new ArrayList<>();
        clock = new MutableClock(Instant.now());
        currentSnapshot = new ResourceSnapshot(50.0, 50.0, 50.0);

        scheduler = new AlertScheduler(
                config,
                () -> currentSnapshot,
            (title, lines) -> sentMessages.add(title + "\n\n" + String.join("\n", lines.values())),

            clock
        );
    }

    @Test
    void testMetricsBelowThresholds_NoAlerts() {
        scheduler.checkOnce();
        assertTrue(sentMessages.isEmpty(), "Уведомления не должны отправляться при нормальной нагрузке");
    }

    @Test
    void testOneThresholdExceeded_SendsAlert() {
        currentSnapshot = new ResourceSnapshot(90.0, 50.0, 50.0);
        scheduler.checkOnce();

        assertEquals(1, sentMessages.size());
        assertTrue(sentMessages.get(0).contains("CPU: 90.0%"));
        assertFalse(sentMessages.get(0).contains("RAM"));
    }

    @Test
    void testMultipleThresholdsExceeded_SendsCombinedAlert() {
        currentSnapshot = new ResourceSnapshot(90.0, 95.0, 50.0);
        scheduler.checkOnce();

        assertEquals(1, sentMessages.size(), "Должно прийти 1 объединённое сообщение");
        String msg = sentMessages.get(0);
        assertTrue(msg.contains("CPU: 90.0%"));
        assertTrue(msg.contains("RAM: 95.0%"));
    }

    @Test
    void testCooldownSuppressesSpam() {
        currentSnapshot = new ResourceSnapshot(90.0, 50.0, 50.0);
        scheduler.checkOnce();
        assertEquals(1, sentMessages.size());

        sentMessages.clear();
        clock.plusSeconds(60);
        scheduler.checkOnce();

        assertTrue(sentMessages.isEmpty(), "Алерт должен быть подавлен из-за cooldown");
    }

    @Test
    void testAlertSentAgainAfterCooldownExpires() {
        currentSnapshot = new ResourceSnapshot(90.0, 50.0, 50.0);
        scheduler.checkOnce();
        sentMessages.clear();

        clock.plusSeconds(305);
        scheduler.checkOnce();

        assertEquals(1, sentMessages.size(), "Алерт должен отправиться после истечения cooldown");
    }

    @Test
    void testMetricsCooldownsAreIndependent() {
        currentSnapshot = new ResourceSnapshot(90.0, 50.0, 50.0);
        scheduler.checkOnce();
        sentMessages.clear();

        clock.plusSeconds(60);
        currentSnapshot = new ResourceSnapshot(95.0, 90.0, 50.0);
        scheduler.checkOnce();

        assertEquals(1, sentMessages.size());
        String msg = sentMessages.get(0);
        assertTrue(msg.contains("RAM"), "Алерт по RAM должен прийти");
        assertFalse(msg.contains("CPU"), "Алерт по CPU должен быть подавлен");
    }

    @Test
    void testDisabledConfigSuppressesAllAlerts() {
        config.setEnabled(false);
        currentSnapshot = new ResourceSnapshot(99.0, 99.0, 99.0);
        scheduler.checkOnce();

        assertTrue(sentMessages.isEmpty());
    }

    @Test
    void testNaNValuesAreIgnored() {
        currentSnapshot = new ResourceSnapshot(Double.NaN, Double.NaN, Double.NaN);
        scheduler.checkOnce();

        assertTrue(sentMessages.isEmpty(), "Double.NaN не должен вызывать ложных алертов или ошибок");
    }

    static class MutableClock extends Clock {
        private Instant instant;
        private final ZoneId zoneId = ZoneId.of("UTC");

        MutableClock(Instant startTime) {
            this.instant = startTime;
        }

        void plusSeconds(long seconds) {
            this.instant = this.instant.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() { return zoneId; }

        @Override
        public Clock withZone(ZoneId zone) { return this; }

        @Override
        public Instant instant() { return instant; }
    }

    @Test
    void testAlertAfterReEnablingMonitoringWhenThresholdStillExceeded() {
        config.setEnabled(false);

        currentSnapshot = new ResourceSnapshot(90.0, 50.0, 50.0);

        scheduler.checkOnce();
        assertTrue(sentMessages.isEmpty());

        config.setEnabled(true);

        scheduler.checkOnce();

        assertEquals(1, sentMessages.size());
        assertTrue(sentMessages.get(0).contains("CPU: 90.0%"));
    }

    @Test
    void testNoAlertForThresholdExceededAndResolvedWhileMonitoringDisabled() {
        config.setEnabled(false);

        currentSnapshot = new ResourceSnapshot(95.0, 50.0, 50.0);
        scheduler.checkOnce();

        assertTrue(sentMessages.isEmpty());

        currentSnapshot = new ResourceSnapshot(40.0, 50.0, 50.0);

        config.setEnabled(true);

        scheduler.checkOnce();

        assertTrue(sentMessages.isEmpty());
    }
    @Test
    void testResolvedNotificationSentWhenMetricReturnsToNormal() {
        currentSnapshot = new ResourceSnapshot(90.0, 50.0, 50.0);
        scheduler.checkOnce();
        assertEquals(1, sentMessages.size());
        assertTrue(sentMessages.get(0).contains("ALERT"));
        sentMessages.clear();

        clock.plusSeconds(30);
        currentSnapshot = new ResourceSnapshot(60.0, 50.0, 50.0);
        scheduler.checkOnce();

        assertEquals(1, sentMessages.size(), "Должно прийти уведомление об устранении проблемы");
        assertTrue(sentMessages.get(0).contains("RESOLVED"));
        assertTrue(sentMessages.get(0).contains("CPU: 60.0%"));
    }

    @Test
    void testNoDuplicateResolvedWhenMetricStaysNormal() {
        currentSnapshot = new ResourceSnapshot(90.0, 50.0, 50.0);
        scheduler.checkOnce();
        currentSnapshot = new ResourceSnapshot(60.0, 50.0, 50.0);
        scheduler.checkOnce();
        sentMessages.clear();

        clock.plusSeconds(30);
        scheduler.checkOnce();

        assertTrue(sentMessages.isEmpty(), "Повторный RESOLVED при стабильной норме не нужен");
    }

    @Test
    void testMultipleMetricsResolved_SendsCombinedNotification() {
        currentSnapshot = new ResourceSnapshot(90.0, 92.0, 50.0);
        scheduler.checkOnce();
        sentMessages.clear();

        clock.plusSeconds(30);
        currentSnapshot = new ResourceSnapshot(50.0, 50.0, 50.0);
        scheduler.checkOnce();

        assertEquals(1, sentMessages.size(), "Должно прийти 1 объединённое сообщение RESOLVED");
        String msg = sentMessages.get(0);
        assertTrue(msg.contains("RESOLVED"));
        assertTrue(msg.contains("CPU: 50.0%"));
        assertTrue(msg.contains("RAM: 50.0%"));
    }

    @Test
    void testFlappingAroundThresholdDoesNotSpam() {

        currentSnapshot = new ResourceSnapshot(86.0, 50.0, 50.0);
        scheduler.checkOnce(); // 1-е сообщение ALERT

        clock.plusSeconds(30);
        currentSnapshot = new ResourceSnapshot(84.0, 50.0, 50.0);
        scheduler.checkOnce(); // 2-е сообщение RESOLVED

        clock.plusSeconds(30);
        currentSnapshot = new ResourceSnapshot(86.0, 50.0, 50.0);
        scheduler.checkOnce(); // подавлено cooldown

        clock.plusSeconds(30);
        currentSnapshot = new ResourceSnapshot(84.0, 50.0, 50.0);
        scheduler.checkOnce(); // ничего не шлёт

        clock.plusSeconds(30);
        currentSnapshot = new ResourceSnapshot(86.0, 50.0, 50.0);
        scheduler.checkOnce(); // снова подавлено cooldown

        assertEquals(2, sentMessages.size(), "При скачках около порога должны уйти только первый ALERT и RESOLVED");
        assertTrue(sentMessages.get(0).contains("ALERT"));
        assertTrue(sentMessages.get(1).contains("RESOLVED"));
    }

    @Test
    void testNewAlertSentAfterRecoveryAndCooldownExpires() {
        currentSnapshot = new ResourceSnapshot(90.0, 50.0, 50.0);
        scheduler.checkOnce();

        clock.plusSeconds(30);
        currentSnapshot = new ResourceSnapshot(50.0, 50.0, 50.0);
        scheduler.checkOnce();
        sentMessages.clear();

        clock.plusSeconds(310);
        currentSnapshot = new ResourceSnapshot(92.0, 50.0, 50.0);
        scheduler.checkOnce();

        assertEquals(1, sentMessages.size(), "После истечения cooldown новый скачок должен вызвать новый ALERT");
        assertTrue(sentMessages.get(0).contains("ALERT"));
        assertTrue(sentMessages.get(0).contains("CPU: 92.0%"));
    }
}
