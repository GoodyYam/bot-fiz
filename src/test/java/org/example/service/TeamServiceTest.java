package org.example.service;

import org.example.database.DatabaseManager;
import org.example.database.MemberRepository;
import org.example.database.SubscriptionRepository;
import org.example.service.model.AlertMetricType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class TeamServiceTest {

    @TempDir
    Path tempDir;

    private TeamService teamService;
    private MemberRepository memberRepository;
    private SubscriptionRepository subscriptionRepository;

    @BeforeEach
    void setUp() throws SQLException {
        DatabaseManager databaseManager = new DatabaseManager(
            tempDir.resolve("test.db").toString()
        );

        databaseManager.initialize();

        teamService = new TeamService(databaseManager);
        memberRepository = new MemberRepository(databaseManager);
        subscriptionRepository = new SubscriptionRepository(databaseManager);

        memberRepository.addMember(1, 100);
    }

    @Test
    void shouldRecognizeMember() throws SQLException {
        assertTrue(teamService.isMember(1));
    }

    @Test
    void shouldRejectUnknownMember() throws SQLException {
        assertFalse(teamService.isMember(2));
    }

    @Test
    void shouldAllowAccessForMember() {
        assertDoesNotThrow(() -> teamService.requireMember(1));
    }

    @Test
    void shouldDenyAccessForNonMember() {
        assertThrows(SecurityException.class, () ->
            teamService.requireMember(2)
        );
    }

    @Test
    void shouldLeaveTeam() throws SQLException {
        assertTrue(teamService.leaveTeam(1));
        assertFalse(teamService.isMember(1));
    }

    @Test
    void shouldNotLeaveTeamTwice() throws SQLException {
        teamService.leaveTeam(1);

        assertFalse(teamService.leaveTeam(1));
    }

    @Test
    void shouldRemoveSubscriptionsAfterLeaving() throws SQLException {
        subscriptionRepository.subscribe(1, AlertMetricType.CPU);
        subscriptionRepository.subscribe(1, AlertMetricType.RAM);

        teamService.leaveTeam(1);

        assertTrue(subscriptionRepository.getSubscriptions(1).isEmpty());
    }

    @Test
    void shouldNotAffectOtherMembers() throws SQLException {
        memberRepository.addMember(2, 200);

        teamService.leaveTeam(1);

        assertTrue(teamService.isMember(2));
    }
}
