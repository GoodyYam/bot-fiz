package org.example.database;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseManagerTest {

    @TempDir
    Path tempDir;

    private DatabaseManager databaseManager;

    @BeforeEach
    void setUp() throws SQLException {
        Path dbPath = tempDir.resolve("test.db");
        databaseManager = new DatabaseManager(dbPath.toString());
        databaseManager.initialize();
    }

    @Test
    void shouldCreateTables() throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT COUNT(*) FROM sqlite_master
                     WHERE type = 'table'
                     AND name IN ('members', 'subscriptions', 'invites')
                     """)) {

            assertTrue(result.next());
            assertEquals(3, result.getInt(1));
        }
    }

    @Test
    void shouldAllowRepeatedInitialization() {
        assertDoesNotThrow(databaseManager::initialize);
    }

    @Test
    void shouldRejectDuplicateSubscription() throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {

            statement.execute("INSERT INTO members VALUES (1, 100)");
            statement.execute("INSERT INTO subscriptions VALUES (1, 'CPU')");

            assertThrows(SQLException.class, () ->
                statement.execute("INSERT INTO subscriptions VALUES (1, 'CPU')")
            );
        }
    }

    @Test
    void shouldRejectInvalidMetric() throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {

            statement.execute("INSERT INTO members VALUES (1, 100)");

            assertThrows(SQLException.class, () ->
                statement.execute("INSERT INTO subscriptions VALUES (1, 'GPU')")
            );
        }
    }

    @Test
    void shouldRejectSubscriptionForUnknownMember() throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {

            assertThrows(SQLException.class, () ->
                statement.execute("INSERT INTO subscriptions VALUES (999, 'RAM')")
            );
        }
    }

    @Test
    void shouldDeleteSubscriptionsWithMember() throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {

            statement.execute("INSERT INTO members VALUES (1, 100)");
            statement.execute("INSERT INTO subscriptions VALUES (1, 'CPU')");
            statement.execute("INSERT INTO subscriptions VALUES (1, 'RAM')");

            statement.execute("DELETE FROM members WHERE user_id = 1");

            try (ResultSet result = statement.executeQuery(
                "SELECT COUNT(*) FROM subscriptions")) {

                assertTrue(result.next());
                assertEquals(0, result.getInt(1));
            }
        }
    }
}
