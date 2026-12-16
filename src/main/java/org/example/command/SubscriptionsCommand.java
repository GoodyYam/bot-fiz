package org.example.command;

import org.example.service.SubscriptionService;
import org.example.service.model.AlertMetricType;

import java.sql.SQLException;
import java.util.Set;

public class SubscriptionsCommand implements PersonalCommand {
    public static final String TITLE =
        "Подписки: нажмите на показатель, чтобы изменить подписку.";

    private final SubscriptionService service;

    public SubscriptionsCommand(SubscriptionService service) {
        this.service = service;
    }

    @Override
    public String getName() {
        return "subscriptions";
    }

    @Override
    public String getDescription() {
        return "Настроить уведомления CPU, RAM и DISK";
    }

    @Override
    public boolean isPrivate() {
        return false;
    }

    @Override
    public String execute(CommandContext context, String[] args) {
        return args.length == 0 ? TITLE : "Использование: /subscriptions";
    }

    public Set<AlertMetricType> getMetrics(long userId) throws SQLException {
        return service.getSubscriptions(userId);
    }

    public boolean apply(long userId, String data) throws SQLException {
        if (data == null || !data.matches("sub:(on|off):(CPU|RAM|DISK)")) {
            throw new IllegalArgumentException();
        }

        String[] parts = data.split(":");
        AlertMetricType metric = AlertMetricType.valueOf(parts[2]);

        if (parts[1].equals("on")) {
            return service.subscribe(userId, metric);
        }

        return service.unsubscribe(userId, metric);
    }
}
