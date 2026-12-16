package org.example.service;

import org.example.database.DatabaseManager;
import org.example.database.MemberRepository;
import org.example.service.model.AlertMetricType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SubscriptionServiceTest {

    @TempDir
    Path tempDir;

    private SubscriptionService subscriptionService;
    private TeamService teamService;

    @BeforeEach
    void setUp() throws SQLException {
        DatabaseManager databaseManager = new DatabaseManager(
            tempDir.resolve("test.db").toString()
        );

        databaseManager.initialize();

        MemberRepository memberRepository = new MemberRepository(databaseManager);

        memberRepository.addMember(1, 100);
        memberRepository.addMember(2, 200);
        memberRepository.addMember(10, 10);

        teamService = new TeamService(databaseManager);

        AdminAuthService adminAuthService = new AdminAuthService("10,20");

        subscriptionService = new SubscriptionService(
            databaseManager, teamService, adminAuthService
        );
    }

    @Test
    void shouldSubscribeMember() throws SQLException {
        assertTrue(subscriptionService.subscribe(1, AlertMetricType.CPU));

        assertEquals(
            Set.of(AlertMetricType.CPU),
            subscriptionService.getSubscriptions(1)
        );
    }

    @Test
    void shouldUnsubscribeMember() throws SQLException {
        subscriptionService.subscribe(1, AlertMetricType.RAM);

        assertTrue(subscriptionService.unsubscribe(1, AlertMetricType.RAM));
        assertTrue(subscriptionService.getSubscriptions(1).isEmpty());
    }

    @Test
    void shouldRejectSubscriptionForNonMember() {
        assertThrows(SecurityException.class, () ->
            subscriptionService.subscribe(999, AlertMetricType.CPU)
        );
    }

    @Test
    void shouldRejectUnsubscriptionForNonMember() {
        assertThrows(SecurityException.class, () ->
            subscriptionService.unsubscribe(999, AlertMetricType.CPU)
        );
    }

    @Test
    void shouldRejectReadingSubscriptionsForNonMember() {
        assertThrows(SecurityException.class, () ->
            subscriptionService.getSubscriptions(999)
        );
    }

    @Test
    void shouldReturnAdminsWithoutSubscribers() throws SQLException {
        assertEquals(
            Set.of(10L, 20L),
            subscriptionService.getRecipients(AlertMetricType.CPU)
        );
    }

    @Test
    void shouldIncludeAdminsAndSubscribers() throws SQLException {
        subscriptionService.subscribe(1, AlertMetricType.CPU);

        assertEquals(
            Set.of(10L, 20L, 100L),
            subscriptionService.getRecipients(AlertMetricType.CPU)
        );
    }

    @Test
    void shouldFilterRecipientsByMetric() throws SQLException {
        subscriptionService.subscribe(1, AlertMetricType.CPU);
        subscriptionService.subscribe(2, AlertMetricType.RAM);

        assertEquals(
            Set.of(10L, 20L, 100L),
            subscriptionService.getRecipients(AlertMetricType.CPU)
        );

        assertEquals(
            Set.of(10L, 20L, 200L),
            subscriptionService.getRecipients(AlertMetricType.RAM)
        );
    }

    @Test
    void shouldNotDuplicateAdmin() throws SQLException {
        subscriptionService.subscribe(10, AlertMetricType.DISK);

        assertEquals(
            Set.of(10L, 20L),
            subscriptionService.getRecipients(AlertMetricType.DISK)
        );
    }

    @Test
    void shouldExcludeUnsubscribedMember() throws SQLException {
        subscriptionService.subscribe(1, AlertMetricType.CPU);
        subscriptionService.unsubscribe(1, AlertMetricType.CPU);

        assertEquals(
            Set.of(10L, 20L),
            subscriptionService.getRecipients(AlertMetricType.CPU)
        );
    }

    @Test
    void shouldExcludeMemberAfterLeavingTeam() throws SQLException {
        subscriptionService.subscribe(1, AlertMetricType.RAM);

        teamService.leaveTeam(1);

        assertEquals(
            Set.of(10L, 20L),
            subscriptionService.getRecipients(AlertMetricType.RAM)
        );
    }
}
