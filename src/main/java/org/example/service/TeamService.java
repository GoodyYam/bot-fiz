package org.example.service;

import org.example.database.DatabaseManager;
import org.example.database.MemberRepository;

import java.sql.SQLException;

public class TeamService {
    private final MemberRepository memberRepository;

    public TeamService(DatabaseManager databaseManager) {
        this.memberRepository = new MemberRepository(databaseManager);
    }

    public boolean isMember(long userId) throws SQLException {
        return memberRepository.isMember(userId);
    }

    public void requireMember(long userId) throws SQLException {
        if (!isMember(userId)) {
            throw new SecurityException("Вы не состоите в команде");
        }
    }

    public boolean leaveTeam(long userId) throws SQLException {
        return memberRepository.removeMember(userId);
    }
}
