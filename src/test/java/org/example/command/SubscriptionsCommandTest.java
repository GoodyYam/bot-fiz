package org.example.command;

import org.example.database.DatabaseManager;
import org.example.database.MemberRepository;
import org.example.service.AdminAuthService;
import org.example.service.SubscriptionService;
import org.example.service.TeamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Set;

import static org.example.service.model.AlertMetricType.CPU;
import static org.junit.jupiter.api.Assertions.*;

class SubscriptionsCommandTest {
    private SubscriptionsCommand command;

    @BeforeEach
    void setUp(@TempDir Path temp) throws SQLException {
        var db = new DatabaseManager(temp.resolve("test.db").toString());
        db.initialize();

        new MemberRepository(db).addMember(1, 1);

        var service = new SubscriptionService(
            db, new TeamService(db), new AdminAuthService("10")
        );

        command = new SubscriptionsCommand(service);
    }

    @Test
    void shouldSaveAndRemoveSubscription() throws SQLException {
        assertTrue(command.apply(1, "sub:on:CPU"));
        assertEquals(Set.of(CPU), command.getMetrics(1));

        assertTrue(command.apply(1, "sub:off:CPU"));
        assertTrue(command.getMetrics(1).isEmpty());
    }

    @Test
    void shouldIgnoreRepeatedClick() throws SQLException {
        command.apply(1, "sub:on:CPU");

        assertFalse(command.apply(1, "sub:on:CPU"));
        assertEquals(Set.of(CPU), command.getMetrics(1));
    }

    @Test
    void shouldRejectGuest() {
        assertThrows(SecurityException.class, () ->
            command.apply(2, "sub:on:RAM")
        );
    }

    @Test
    void shouldRejectInvalidButton() {
        assertThrows(IllegalArgumentException.class, () ->
            command.apply(1, "sub:on:GPU")
        );
    }
}
