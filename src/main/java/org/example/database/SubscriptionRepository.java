package org.example.database;

import org.example.service.model.AlertMetricType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

public class SubscriptionRepository {
    private final DatabaseManager databaseManager;

    public SubscriptionRepository(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public boolean subscribe(long userId, AlertMetricType metric)
        throws SQLException {
        String sql = """
                INSERT INTO subscriptions (user_id, metric)
                VALUES (?, ?)
                ON CONFLICT(user_id, metric) DO NOTHING
                """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.setString(2, metric.name());

            return statement.executeUpdate() > 0;
        }
    }

    public boolean unsubscribe(long userId, AlertMetricType metric)
        throws SQLException {
        String sql = """
                DELETE FROM subscriptions
                WHERE user_id = ? AND metric = ?
                """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.setString(2, metric.name());

            return statement.executeUpdate() > 0;
        }
    }

    public Set<AlertMetricType> getSubscriptions(long userId)
        throws SQLException {
        String sql = "SELECT metric FROM subscriptions WHERE user_id = ?";
        Set<AlertMetricType> subscriptions = EnumSet.noneOf(AlertMetricType.class);

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    String metric = result.getString("metric");
                    subscriptions.add(AlertMetricType.valueOf(metric));
                }
            }
        }

        return subscriptions;
    }

    public Set<Long> getSubscriberChatIds(AlertMetricType metric)
        throws SQLException {
        String sql = """
                SELECT m.chat_id
                FROM members m
                JOIN subscriptions s ON m.user_id = s.user_id
                WHERE s.metric = ?
                """;

        Set<Long> chatIds = new HashSet<>();

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, metric.name());

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    chatIds.add(result.getLong("chat_id"));
                }
            }
        }

        return chatIds;
    }
}
