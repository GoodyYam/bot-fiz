package org.example.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

public class InviteRepository {
    private final DatabaseManager databaseManager;

    public InviteRepository(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public void createInvite(UUID token, long createdBy, Instant expiresAt)
        throws SQLException {
        String sql = """
                INSERT INTO invites (token, created_by, expires_at)
                VALUES (?, ?, ?)
                """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, token.toString());
            statement.setLong(2, createdBy);
            statement.setLong(3, expiresAt.getEpochSecond());

            statement.executeUpdate();
        }
    }

    public boolean useInvite(Connection connection, UUID token,
                             long userId, Instant now) throws SQLException {
        String sql = """
                UPDATE invites
                SET used_by = ?
                WHERE token = ?
                AND used_by IS NULL
                AND expires_at > ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, token.toString());
            statement.setLong(3, now.getEpochSecond());

            return statement.executeUpdate() > 0;
        }
    }
}
