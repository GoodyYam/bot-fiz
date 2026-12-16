package org.example.service;

import org.example.database.DatabaseManager;
import org.example.database.SubscriptionRepository;
import org.example.service.model.AlertMetricType;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;

public class SubscriptionService {
    private final SubscriptionRepository subscriptionRepository;
    private final TeamService teamService;
    private final AdminAuthService adminAuthService;

    public SubscriptionService(DatabaseManager databaseManager,
                               TeamService teamService,
                               AdminAuthService adminAuthService) {
        this.subscriptionRepository = new SubscriptionRepository(databaseManager);
        this.teamService = teamService;
        this.adminAuthService = adminAuthService;
    }

    public boolean subscribe(long userId, AlertMetricType metric)
        throws SQLException {
        teamService.requireMember(userId);

        return subscriptionRepository.subscribe(userId, metric);
    }

    public boolean unsubscribe(long userId, AlertMetricType metric)
        throws SQLException {
        teamService.requireMember(userId);

        return subscriptionRepository.unsubscribe(userId, metric);
    }

    public Set<AlertMetricType> getSubscriptions(long userId)
        throws SQLException {
        teamService.requireMember(userId);

        return subscriptionRepository.getSubscriptions(userId);
    }

    public Set<Long> getRecipients(AlertMetricType metric)
        throws SQLException {
        Set<Long> recipients = new HashSet<>(adminAuthService.getAdminIds());

        recipients.addAll(
            subscriptionRepository.getSubscriberChatIds(metric)
        );

        return recipients;
    }
}
