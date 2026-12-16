package org.example.database;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class MemberRepositoryTest {

    @TempDir
    Path tempDir;

    private DatabaseManager databaseManager;
    private MemberRepository repository;

    @BeforeEach
    void setUp() throws SQLException {
        databaseManager = new DatabaseManager(
            tempDir.resolve("test.db").toString()
        );
        databaseManager.initialize();
        repository = new MemberRepository(databaseManager);
    }

    @Test
    void shouldAddMember() throws SQLException {
        assertTrue(repository.addMember(1, 100));
        assertTrue(repository.isMember(1));
    }

    @Test
    void shouldReturnFalseForUnknownMember() throws SQLException {
        assertFalse(repository.isMember(999));
    }

    @Test
    void shouldNotAddDuplicateMember() throws SQLException {
        repository.addMember(1, 100);

        assertFalse(repository.addMember(1, 100));
    }

    @Test
    void shouldRejectDuplicateChatId() throws SQLException {
        repository.addMember(1, 100);

        assertThrows(SQLException.class, () ->
            repository.addMember(2, 100)
        );
    }

    @Test
    void shouldRemoveMember() throws SQLException {
        repository.addMember(1, 100);

        assertTrue(repository.removeMember(1));
        assertFalse(repository.isMember(1));
    }

    @Test
    void shouldNotRemoveUnknownMember() throws SQLException {
        assertFalse(repository.removeMember(999));
    }

    @Test
    void shouldSupportLargeTelegramIds() throws SQLException {
        long userId = 5_000_000_000L;
        long chatId = 6_000_000_000L;

        assertTrue(repository.addMember(userId, chatId));
        assertTrue(repository.isMember(userId));
    }

    @Test
    void shouldRollbackMemberAddition() throws SQLException {
        try (Connection connection = databaseManager.getConnection()) {
            connection.setAutoCommit(false);

            assertTrue(repository.addMember(connection, 1, 100));

            connection.rollback();
        }

        assertFalse(repository.isMember(1));
    }
}
