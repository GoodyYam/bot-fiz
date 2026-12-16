package org.example.service;

import org.example.database.DatabaseManager;
import org.example.database.MemberRepository;
import org.example.service.model.AlertConfig;
import org.example.service.model.ResourceSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.example.service.model.AlertMetricType.*;
import static org.junit.jupiter.api.Assertions.*;

class SubscriptionAlertNotifierTest {
    private final Map<Long, List<String>> sent = new HashMap<>();
    private DatabaseManager db;
    private SubscriptionService subscriptions;
    private ResourceSnapshot snapshot;
    private AlertScheduler scheduler;

    @BeforeEach
    void setUp(@TempDir Path temp) throws SQLException {
        db = new DatabaseManager(temp.resolve("test.db").toString());
        db.initialize();
        var members = new MemberRepository(db);
        var admins = new AdminAuthService("100");
        subscriptions = new SubscriptionService(db, new TeamService(db), admins);

        members.addMember(100, 100);
        members.addMember(2, 200);
        members.addMember(3, 300);
        members.addMember(4, 400);
        members.addMember(5, 500);
        subscriptions.subscribe(100, CPU);
        subscriptions.subscribe(2, CPU);
        subscriptions.subscribe(3, RAM);
        subscriptions.subscribe(4, DISK);

        var notifier = new SubscriptionAlertNotifier(subscriptions, admins,
            (id, text) -> sent.computeIfAbsent(id, key -> new ArrayList<>()).add(text));
        scheduler = new AlertScheduler(AlertConfig.defaults(), () -> snapshot, notifier);
    }

    private void check(double cpu, double ram, double disk) {
        snapshot = new ResourceSnapshot(cpu, ram, disk);
        scheduler.checkOnce();
    }

    private String onlyMessage(long chatId) {
        List<String> messages = sent.getOrDefault(chatId, List.of());
        assertEquals(1, messages.size(), "Чат " + chatId);
        return messages.get(0);
    }

    @Test
    void shouldFilterSimultaneousAlertsAndAvoidDuplicates() {
        check(95, 96, 20);
        assertEquals(Set.of(100L, 200L, 300L), sent.keySet());
        String admin = onlyMessage(100);
        assertTrue(admin.contains("ALERT") && admin.contains("CPU:") && admin.contains("RAM:"));
        assertTrue(onlyMessage(200).contains("CPU:"));
        assertFalse(onlyMessage(200).contains("RAM:"));
        assertTrue(onlyMessage(300).contains("RAM:"));
        assertFalse(onlyMessage(300).contains("CPU:"));
    }

    @Test
    void shouldFilterRecoveryAndKeepCooldown() {
        check(95, 96, 20);
        sent.clear();
        check(20, 20, 20);
        assertEquals(Set.of(100L, 200L, 300L), sent.keySet());
        assertTrue(onlyMessage(100).contains("RESOLVED"));
        assertTrue(onlyMessage(200).contains("RESOLVED"));
        assertTrue(onlyMessage(200).contains("CPU:"));
        assertFalse(onlyMessage(200).contains("RAM:"));
        assertTrue(onlyMessage(300).contains("RAM:"));
        assertFalse(onlyMessage(300).contains("CPU:"));
        sent.clear();
        check(95, 96, 20);
        assertTrue(sent.isEmpty());
    }

    @Test
    void shouldSeparateNewAlertFromRecovery() {
        check(95, 20, 20);
        sent.clear();
        check(20, 20, 98);
        assertEquals(Set.of(100L, 200L, 400L), sent.keySet());
        assertEquals(2, sent.get(100L).size());
        assertTrue(onlyMessage(200).contains("RESOLVED"));
        assertTrue(onlyMessage(400).contains("ALERT"));
        assertTrue(onlyMessage(400).contains("Disk:"));
    }

    @Test
    void shouldCombineMetricsForOneSubscriber() throws SQLException {
        subscriptions.subscribe(2, RAM);
        check(95, 96, 98);
        String text = onlyMessage(200);
        assertTrue(text.contains("CPU:") && text.contains("RAM:"));
        assertFalse(text.contains("Disk:"));
    }

    @Test
    void shouldRefreshRecipientsAfterUnsubscribeAndLeave() throws SQLException {
        check(95, 96, 20);
        sent.clear();
        subscriptions.unsubscribe(2, CPU);
        new TeamService(db).leaveTeam(3);
        check(20, 20, 20);
        assertEquals(Set.of(100L), sent.keySet());
        assertTrue(onlyMessage(100).contains("RESOLVED"));
    }

    @Test
    void shouldStillNotifyAdminsWhenDatabaseQueryFails() throws SQLException {
        try (var connection = db.getConnection(); var statement = connection.createStatement()) {
            statement.execute("ALTER TABLE subscriptions RENAME TO unavailable_subscriptions");
        }
        check(95, 20, 20);
        assertEquals(Set.of(100L), sent.keySet());
        assertTrue(onlyMessage(100).contains("CPU:"));
    }
}
