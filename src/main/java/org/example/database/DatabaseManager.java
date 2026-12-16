package org.example.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {
    private final String url;

    public DatabaseManager(String path) {
        this.url = "jdbc:sqlite:" + path;
    }

    public Connection getConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(url);

        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        } catch (SQLException e) {
            connection.close();
            throw e;
        }

        return connection;
    }

    public void initialize() throws SQLException {
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS members (
                        user_id INTEGER PRIMARY KEY,
                        chat_id INTEGER NOT NULL UNIQUE
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS subscriptions (
                        user_id INTEGER NOT NULL,
                        metric TEXT NOT NULL CHECK (metric IN ('CPU', 'RAM', 'DISK')),
                        PRIMARY KEY (user_id, metric),
                        FOREIGN KEY (user_id) REFERENCES members(user_id)
                            ON DELETE CASCADE
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS invites (
                        token TEXT PRIMARY KEY NOT NULL,
                        created_by INTEGER NOT NULL,
                        expires_at INTEGER NOT NULL,
                        used_by INTEGER
                    )
                    """);
        }
    }
}
