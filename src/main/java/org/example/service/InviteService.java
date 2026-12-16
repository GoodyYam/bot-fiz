package org.example.service;

import org.example.database.DatabaseManager;
import org.example.database.InviteRepository;
import org.example.database.MemberRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public class InviteService {
    private static final Duration INVITE_LIFETIME = Duration.ofHours(24);

    private final DatabaseManager databaseManager;
    private final InviteRepository inviteRepository;
    private final MemberRepository memberRepository;
    private final AdminAuthService adminAuthService;
    private final Clock clock;

    public InviteService(DatabaseManager databaseManager,
                         AdminAuthService adminAuthService) {
        this(databaseManager, adminAuthService, Clock.systemUTC());
    }

    public InviteService(DatabaseManager databaseManager,
                         AdminAuthService adminAuthService,
                         Clock clock) {
        this.databaseManager = databaseManager;
        this.adminAuthService = adminAuthService;
        this.inviteRepository = new InviteRepository(databaseManager);
        this.memberRepository = new MemberRepository(databaseManager);
        this.clock = clock;
    }

    public UUID createInvite(long adminId) throws SQLException {
        if (!adminAuthService.isAdmin(adminId)) {
            throw new SecurityException("Недостаточно прав для создания приглашения");
        }

        UUID token = UUID.randomUUID();
        Instant expiresAt = clock.instant().plus(INVITE_LIFETIME);

        inviteRepository.createInvite(token, adminId, expiresAt);

        return token;
    }

    public JoinResult joinTeam(UUID token, long userId, long chatId)
        throws SQLException {
        try (Connection connection = databaseManager.getConnection()) {
            connection.setAutoCommit(false);

            try {
                boolean used = inviteRepository.useInvite(
                    connection, token, userId, clock.instant()
                );

                if (!used) {
                    connection.rollback();
                    return JoinResult.INVALID_INVITE;
                }

                boolean added = memberRepository.addMember(
                    connection, userId, chatId
                );

                if (!added) {
                    connection.rollback();
                    return JoinResult.ALREADY_MEMBER;
                }

                connection.commit();
                return JoinResult.SUCCESS;

            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    public enum JoinResult {
        SUCCESS,
        INVALID_INVITE,
        ALREADY_MEMBER
    }
}
