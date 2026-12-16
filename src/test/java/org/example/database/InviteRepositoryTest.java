package org.example.database;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InviteRepositoryTest {

    @TempDir
    Path tempDir;

    private DatabaseManager databaseManager;
    private InviteRepository repository;
    private UUID token;
    private Instant now;

    @BeforeEach
    void setUp() throws SQLException {
        databaseManager = new DatabaseManager(
            tempDir.resolve("test.db").toString()
        );

        databaseManager.initialize();
        repository = new InviteRepository(databaseManager);

        token = UUID.randomUUID();
        now = Instant.parse("2026-12-16T12:00:00Z");
    }

    @Test
    void shouldUseValidInvite() throws SQLException {
        repository.createInvite(token, 1, now.plusSeconds(3600));

        try (Connection connection = databaseManager.getConnection()) {
            assertTrue(repository.useInvite(connection, token, 2, now));
        }
    }

    @Test
    void shouldRejectUnknownInvite() throws SQLException {
        try (Connection connection = databaseManager.getConnection()) {
            assertFalse(repository.useInvite(connection, token, 2, now));
        }
    }

    @Test
    void shouldRejectExpiredInvite() throws SQLException {
        repository.createInvite(token, 1, now.minusSeconds(60));

        try (Connection connection = databaseManager.getConnection()) {
            assertFalse(repository.useInvite(connection, token, 2, now));
        }
    }

    @Test
    void shouldRejectInviteAtExpirationTime() throws SQLException {
        repository.createInvite(token, 1, now);

        try (Connection connection = databaseManager.getConnection()) {
            assertFalse(repository.useInvite(connection, token, 2, now));
        }
    }

    @Test
    void shouldNotAllowRepeatedUse() throws SQLException {
        repository.createInvite(token, 1, now.plusSeconds(3600));

        try (Connection connection = databaseManager.getConnection()) {
            assertTrue(repository.useInvite(connection, token, 2, now));
            assertFalse(repository.useInvite(connection, token, 3, now));
        }
    }

    @Test
    void shouldRejectDuplicateToken() throws SQLException {
        repository.createInvite(token, 1, now.plusSeconds(3600));

        assertThrows(SQLException.class, () ->
            repository.createInvite(token, 2, now.plusSeconds(7200))
        );
    }

    @Test
    void shouldAllowDifferentInvites() throws SQLException {
        UUID secondToken = UUID.randomUUID();

        repository.createInvite(token, 1, now.plusSeconds(3600));
        repository.createInvite(secondToken, 1, now.plusSeconds(3600));

        try (Connection connection = databaseManager.getConnection()) {
            assertTrue(repository.useInvite(connection, token, 2, now));
            assertTrue(repository.useInvite(connection, secondToken, 3, now));
        }
    }

    @Test
    void shouldRestoreInviteAfterRollback() throws SQLException {
        repository.createInvite(token, 1, now.plusSeconds(3600));

        try (Connection connection = databaseManager.getConnection()) {
            connection.setAutoCommit(false);

            assertTrue(repository.useInvite(connection, token, 2, now));

            connection.rollback();
        }

        try (Connection connection = databaseManager.getConnection()) {
            assertTrue(repository.useInvite(connection, token, 3, now));
        }
    }
}
