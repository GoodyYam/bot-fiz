package org.example.service;

import org.example.database.DatabaseManager;
import org.example.database.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InviteServiceTest {

    @TempDir
    Path tempDir;

    private DatabaseManager databaseManager;
    private MemberRepository memberRepository;
    private AdminAuthService adminAuthService;
    private InviteService inviteService;
    private Clock clock;

    @BeforeEach
    void setUp() throws SQLException {
        databaseManager = new DatabaseManager(
            tempDir.resolve("test.db").toString()
        );

        databaseManager.initialize();

        memberRepository = new MemberRepository(databaseManager);
        adminAuthService = new AdminAuthService("1");

        clock = Clock.fixed(
            Instant.parse("2026-12-16T12:00:00Z"),
            ZoneOffset.UTC
        );

        inviteService = new InviteService(
            databaseManager, adminAuthService, clock
        );
    }

    @Test
    void shouldCreateInviteForAdmin() throws SQLException {
        UUID token = inviteService.createInvite(1);

        assertNotNull(token);
    }

    @Test
    void shouldRejectInviteCreationForNonAdmin() {
        assertThrows(SecurityException.class, () ->
            inviteService.createInvite(2)
        );
    }

    @Test
    void shouldGenerateDifferentTokens() throws SQLException {
        UUID first = inviteService.createInvite(1);
        UUID second = inviteService.createInvite(1);

        assertNotEquals(first, second);
    }

    @Test
    void shouldJoinTeamWithValidInvite() throws SQLException {
        UUID token = inviteService.createInvite(1);

        InviteService.JoinResult result = inviteService.joinTeam(
            token, 2, 200
        );

        assertEquals(InviteService.JoinResult.SUCCESS, result);
        assertTrue(memberRepository.isMember(2));
    }

    @Test
    void shouldRejectUnknownInvite() throws SQLException {
        InviteService.JoinResult result = inviteService.joinTeam(
            UUID.randomUUID(), 2, 200
        );

        assertEquals(InviteService.JoinResult.INVALID_INVITE, result);
        assertFalse(memberRepository.isMember(2));
    }

    @Test
    void shouldRejectUsedInvite() throws SQLException {
        UUID token = inviteService.createInvite(1);

        inviteService.joinTeam(token, 2, 200);

        InviteService.JoinResult result = inviteService.joinTeam(
            token, 3, 300
        );

        assertEquals(InviteService.JoinResult.INVALID_INVITE, result);
        assertFalse(memberRepository.isMember(3));
    }

    @Test
    void shouldRejectExpiredInvite() throws SQLException {
        UUID token = inviteService.createInvite(1);

        Clock futureClock = Clock.offset(clock, Duration.ofHours(24));

        InviteService futureService = new InviteService(
            databaseManager, adminAuthService, futureClock
        );

        assertEquals(
            InviteService.JoinResult.INVALID_INVITE,
            futureService.joinTeam(token, 2, 200)
        );

        assertFalse(memberRepository.isMember(2));
    }

    @Test
    void shouldAcceptInviteBeforeExpiration() throws SQLException {
        UUID token = inviteService.createInvite(1);

        Clock futureClock = Clock.offset(clock, Duration.ofHours(23));

        InviteService futureService = new InviteService(
            databaseManager, adminAuthService, futureClock
        );

        assertEquals(
            InviteService.JoinResult.SUCCESS,
            futureService.joinTeam(token, 2, 200)
        );
    }

    @Test
    void shouldKeepInviteWhenUserAlreadyJoined() throws SQLException {
        memberRepository.addMember(2, 200);

        UUID token = inviteService.createInvite(1);

        assertEquals(
            InviteService.JoinResult.ALREADY_MEMBER,
            inviteService.joinTeam(token, 2, 200)
        );

        assertEquals(
            InviteService.JoinResult.SUCCESS,
            inviteService.joinTeam(token, 3, 300)
        );
    }

    @Test
    void shouldRollbackOnDatabaseError() throws SQLException {
        memberRepository.addMember(2, 200);

        UUID token = inviteService.createInvite(1);

        assertThrows(SQLException.class, () ->
            inviteService.joinTeam(token, 3, 200)
        );

        assertFalse(memberRepository.isMember(3));

        assertEquals(
            InviteService.JoinResult.SUCCESS,
            inviteService.joinTeam(token, 3, 300)
        );
    }
}
