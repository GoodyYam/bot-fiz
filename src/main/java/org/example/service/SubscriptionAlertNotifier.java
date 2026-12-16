package org.example.service;

import org.example.service.model.AlertMetricType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

public class SubscriptionAlertNotifier implements AlertNotifier {
    private static final Logger log = LoggerFactory.getLogger(SubscriptionAlertNotifier.class);

    private final SubscriptionService subscriptions;
    private final AdminAuthService admins;
    private final BiConsumer<Long, String> sender;

    public SubscriptionAlertNotifier(SubscriptionService subscriptions,
                                     AdminAuthService admins,
                                     BiConsumer<Long, String> sender) {
        this.subscriptions = subscriptions;
        this.admins = admins;
        this.sender = sender;
    }

    @Override
    public void send(String title, Map<AlertMetricType, String> lines) {
        Map<Long, List<String>> byChat = new LinkedHashMap<>();

        for (var entry : lines.entrySet()) {
            Set<Long> recipients;
            try {
                recipients = subscriptions.getRecipients(entry.getKey());
            } catch (SQLException e) {
                log.error("Не удалось прочитать подписки для {}", entry.getKey(), e);
                recipients = admins.getAdminIds();
            }

            for (long chatId : recipients) {
                byChat.computeIfAbsent(chatId, id -> new ArrayList<>()).add(entry.getValue());
            }
        }

        for (var entry : byChat.entrySet()) {
            String message = title + "\n\n" + String.join("\n", entry.getValue());
            try {
                sender.accept(entry.getKey(), message);
            } catch (RuntimeException e) {
                log.error("Ошибка отправки уведомления", e);
            }
        }
    }
}
