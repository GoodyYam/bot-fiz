package org.example;

import org.example.command.CommandContext;
import org.example.command.InviteCommand;
import org.example.command.LeaveCommand;
import org.example.command.StartCommand;
import org.example.database.DatabaseManager;
import org.example.service.AdminAuthService;
import org.example.service.DefaultSystemMetricsService;
import org.example.service.InviteService;
import org.example.service.TeamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class TeamCommandsTest {

    @TempDir
    Path tempDir;

    private CommandHandler handler;
    private InviteService inviteService;
    private TeamService teamService;

    private static final long ADMIN_ID = 100L;
    private static final long USER_ID = 200L;

    @BeforeEach
    void setUp() throws SQLException {
        DatabaseManager databaseManager = new DatabaseManager(
            tempDir.resolve("test.db").toString()
        );

        databaseManager.initialize();

        AdminAuthService adminAuthService = new AdminAuthService("100");

        inviteService = new InviteService(databaseManager, adminAuthService);
        teamService = new TeamService(databaseManager);

        handler = new CommandHandler(
            new DefaultSystemMetricsService(), adminAuthService
        );

        handler.registerCommand(new InviteCommand(inviteService, "TestBot"));
        handler.registerCommand(new StartCommand(inviteService));
        handler.registerCommand(new LeaveCommand(teamService));
    }

    @Test
    void shouldCreateInviteForAdmin() {
        String response = handler.handle("/invite", ADMIN_ID);

        assertTrue(response.contains("https://t.me/TestBot?start="));
    }

    @Test
    void shouldRejectInviteForGuest() {
        String response = handler.handle("/invite", USER_ID);

        assertTrue(response.contains("Отказ в доступе"));
        assertFalse(response.contains("https://t.me/"));
    }

    @Test
    void shouldRejectInviteWithArguments() {
        String response = handler.handle("/invite test", ADMIN_ID);

        assertTrue(response.contains("Использование"));
    }

    @Test
    void shouldShowWelcomeMessage() {
        String response = handler.handle("/start", USER_ID);

        assertTrue(response.contains("Добро пожаловать"));
    }

    @Test
    void shouldRejectInvalidToken() throws SQLException {
        String response = handler.handle("/start invalid", USER_ID);

        assertTrue(response.contains("Некорректная"));
        assertFalse(teamService.isMember(USER_ID));
    }

    @Test
    void shouldJoinTeam() throws SQLException {
        UUID token = inviteService.createInvite(ADMIN_ID);

        String response = handler.handle("/start " + token, USER_ID);

        assertTrue(response.contains("успешно"));
        assertTrue(teamService.isMember(USER_ID));
    }

    @Test
    void shouldRejectReusedInvite() throws SQLException {
        UUID token = inviteService.createInvite(ADMIN_ID);

        handler.handle("/start " + token, USER_ID);

        String response = handler.handle("/start " + token, 300L);

        assertTrue(response.contains("недействительно"));
        assertFalse(teamService.isMember(300L));
    }

    @Test
    void shouldRequireLeaveConfirmation() throws SQLException {
        UUID token = inviteService.createInvite(ADMIN_ID);
        handler.handle("/start " + token, USER_ID);

        String response = handler.handle("/leave", USER_ID);

        assertTrue(response.contains("/leave confirm"));
        assertTrue(teamService.isMember(USER_ID));
    }

    @Test
    void shouldLeaveTeamAfterConfirmation() throws SQLException {
        UUID token = inviteService.createInvite(ADMIN_ID);
        handler.handle("/start " + token, USER_ID);

        String response = handler.handle("/leave confirm", USER_ID);

        assertTrue(response.contains("покинули"));
        assertFalse(teamService.isMember(USER_ID));
    }

    @Test
    void shouldRejectLeavingForNonMember() {
        String response = handler.handle("/leave confirm", USER_ID);

        assertTrue(response.contains("не состоите"));
    }

    @Test
    void shouldBlockInviteInGroupChat() {
        CommandContext context = new CommandContext(ADMIN_ID, -1000L, false);

        String response = handler.handle("/invite", context);

        assertTrue(response.contains("личном чате"));
        assertFalse(response.contains("https://t.me/"));
    }

    @Test
    void shouldBlockJoiningInGroupChat() throws SQLException {
        UUID token = inviteService.createInvite(ADMIN_ID);
        CommandContext context = new CommandContext(USER_ID, -1000L, false);

        handler.handle("/start " + token, context);

        assertFalse(teamService.isMember(USER_ID));

        handler.handle("/start " + token, USER_ID);

        assertTrue(teamService.isMember(USER_ID));
    }

    @Test
    void shouldHideAdminCommandsFromGuest() {
        String response = handler.handle("/help", USER_ID);

        assertFalse(response.contains("/invite"));
        assertFalse(response.contains("/cpu"));
        assertFalse(response.contains("/alerts"));
        assertTrue(response.contains("/start"));
    }

    @Test
    void shouldShowAdminCommandsToAdmin() {
        String response = handler.handle("/help", ADMIN_ID);

        assertTrue(response.contains("/invite"));
        assertTrue(response.contains("/cpu"));
        assertTrue(response.contains("/alerts"));
    }

    @Test
    void shouldHidePrivateCommandDescription() {
        String response = handler.handle("/help invite", USER_ID);

        assertTrue(response.contains("не найдена"));
    }

    @Test
    void shouldCompleteInvitationFlow() throws SQLException {
        String response = handler.handle("/invite", ADMIN_ID);

        Pattern pattern = Pattern.compile("start=([a-f0-9-]{36})");
        Matcher matcher = pattern.matcher(response);

        assertTrue(matcher.find());

        String token = matcher.group(1);

        handler.handle("/start " + token, USER_ID);

        assertTrue(teamService.isMember(USER_ID));

        handler.handle("/leave confirm", USER_ID);

        assertFalse(teamService.isMember(USER_ID));
    }
}
