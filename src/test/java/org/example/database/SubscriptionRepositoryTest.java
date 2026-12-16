package org.example.database;

import org.example.service.model.AlertMetricType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SubscriptionRepositoryTest {

    @TempDir
    Path tempDir;

    private MemberRepository memberRepository;
    private SubscriptionRepository repository;

    @BeforeEach
    void setUp() throws SQLException {
        DatabaseManager databaseManager = new DatabaseManager(
            tempDir.resolve("test.db").toString()
        );

        databaseManager.initialize();

        memberRepository = new MemberRepository(databaseManager);
        repository = new SubscriptionRepository(databaseManager);

        memberRepository.addMember(1, 100);
        memberRepository.addMember(2, 200);
    }

    @Test
    void shouldSubscribeToMetric() throws SQLException {
        assertTrue(repository.subscribe(1, AlertMetricType.CPU));

        assertEquals(
            Set.of(AlertMetricType.CPU),
            repository.getSubscriptions(1)
        );
    }

    @Test
    void shouldNotCreateDuplicateSubscription() throws SQLException {
        repository.subscribe(1, AlertMetricType.CPU);

        assertFalse(repository.subscribe(1, AlertMetricType.CPU));
        assertEquals(1, repository.getSubscriptions(1).size());
    }

    @Test
    void shouldSupportMultipleSubscriptions() throws SQLException {
        repository.subscribe(1, AlertMetricType.CPU);
        repository.subscribe(1, AlertMetricType.RAM);
        repository.subscribe(1, AlertMetricType.DISK);

        assertEquals(
            Set.of(AlertMetricType.CPU, AlertMetricType.RAM, AlertMetricType.DISK),
            repository.getSubscriptions(1)
        );
    }

    @Test
    void shouldUnsubscribeFromMetric() throws SQLException {
        repository.subscribe(1, AlertMetricType.CPU);

        assertTrue(repository.unsubscribe(1, AlertMetricType.CPU));
        assertTrue(repository.getSubscriptions(1).isEmpty());
    }

    @Test
    void shouldNotUnsubscribeFromMissingMetric() throws SQLException {
        assertFalse(repository.unsubscribe(1, AlertMetricType.RAM));
    }

    @Test
    void shouldKeepOtherSubscriptions() throws SQLException {
        repository.subscribe(1, AlertMetricType.CPU);
        repository.subscribe(1, AlertMetricType.RAM);

        repository.unsubscribe(1, AlertMetricType.CPU);

        assertEquals(
            Set.of(AlertMetricType.RAM),
            repository.getSubscriptions(1)
        );
    }

    @Test
    void shouldReturnEmptySubscriptions() throws SQLException {
        assertTrue(repository.getSubscriptions(1).isEmpty());
    }

    @Test
    void shouldReturnOnlySubscribedChatIds() throws SQLException {
        repository.subscribe(1, AlertMetricType.CPU);
        repository.subscribe(2, AlertMetricType.RAM);

        assertEquals(
            Set.of(100L),
            repository.getSubscriberChatIds(AlertMetricType.CPU)
        );
    }

    @Test
    void shouldReturnMultipleSubscribers() throws SQLException {
        repository.subscribe(1, AlertMetricType.DISK);
        repository.subscribe(2, AlertMetricType.DISK);

        assertEquals(
            Set.of(100L, 200L),
            repository.getSubscriberChatIds(AlertMetricType.DISK)
        );
    }

    @Test
    void shouldRejectUnknownMember() {
        assertThrows(SQLException.class, () ->
            repository.subscribe(999, AlertMetricType.CPU)
        );
    }

    @Test
    void shouldRemoveSubscriptionsAfterMemberDeletion() throws SQLException {
        repository.subscribe(1, AlertMetricType.CPU);
        repository.subscribe(2, AlertMetricType.CPU);

        memberRepository.removeMember(1);

        assertEquals(
            Set.of(200L),
            repository.getSubscriberChatIds(AlertMetricType.CPU)
        );

        assertTrue(repository.getSubscriptions(1).isEmpty());
    }
}
