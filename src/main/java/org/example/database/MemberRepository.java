package org.example.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class MemberRepository {
    private final DatabaseManager databaseManager;

    public MemberRepository(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public boolean addMember(long userId, long chatId) throws SQLException {
        try (Connection connection = databaseManager.getConnection()) {
            return addMember(connection, userId, chatId);
        }
    }

    public boolean addMember(Connection connection, long userId, long chatId)
        throws SQLException {
        String sql = """
                INSERT INTO members (user_id, chat_id)
                VALUES (?, ?)
                ON CONFLICT(user_id) DO NOTHING
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, chatId);

            return statement.executeUpdate() > 0;
        }
    }

    public boolean isMember(long userId) throws SQLException {
        String sql = "SELECT 1 FROM members WHERE user_id = ?";

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public boolean removeMember(long userId) throws SQLException {
        String sql = "DELETE FROM members WHERE user_id = ?";

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            return statement.executeUpdate() > 0;
        }
    }
}
