package org.example;

import org.example.service.AdminAuthService;
import org.example.service.AlertNotifier;
import org.example.service.SubscriptionAlertNotifier;
import org.example.service.AlertScheduler;
import org.example.service.CpuMonitorService;
import org.example.service.DefaultSystemMetricsService;
import org.example.service.SystemMetricsService;
import org.example.service.model.AlertConfig;
import org.example.service.model.RamMetrics;
import org.example.service.model.ResourceSnapshot;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;

import org.example.command.InviteCommand;
import org.example.command.LeaveCommand;
import org.example.command.StartCommand;
import org.example.database.DatabaseManager;
import org.example.service.InviteService;
import org.example.service.TeamService;

import org.example.command.SubscriptionsCommand;
import org.example.service.SubscriptionService;

import java.sql.SQLException;

import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) throws SQLException {
        String botToken = System.getenv("BOT_TOKEN");
        if (botToken == null || botToken.isBlank()) {
            throw new IllegalStateException("Переменная окружения BOT_TOKEN не задана!");
        }

        SystemMetricsService metricsService = new DefaultSystemMetricsService();
        CpuMonitorService cpuMonitorService = new CpuMonitorService();
        AdminAuthService adminAuthService = new AdminAuthService();
        AlertConfig alertConfig = AlertConfig.defaults();

        String botUsername = System.getenv("BOT_USERNAME");

        if (botUsername == null || botUsername.isBlank()) {
            throw new IllegalStateException("Переменная окружения BOT_USERNAME не задана!");
        }

        botUsername = botUsername.trim().replaceFirst("^@", "");

        if (!botUsername.matches("[a-zA-Z0-9_]+")) {
            throw new IllegalStateException("Некорректный BOT_USERNAME");
        }

        String databasePath = System.getenv("DB_PATH");

        if (databasePath == null || databasePath.isBlank()) {
            databasePath = "bot-fiz.db";
        }

        DatabaseManager databaseManager = new DatabaseManager(databasePath);
        databaseManager.initialize();

        InviteService inviteService = new InviteService(
            databaseManager, adminAuthService
        );

        TeamService teamService = new TeamService(databaseManager);

        CommandHandler handler = new CommandHandler(
            metricsService, adminAuthService, alertConfig
        );

        handler.registerCommand(new InviteCommand(inviteService, botUsername));
        handler.registerCommand(new StartCommand(inviteService));
        handler.registerCommand(new LeaveCommand(teamService));

        SubscriptionService subscriptions = new SubscriptionService(
            databaseManager, teamService, adminAuthService
        );

        SubscriptionsCommand subscriptionsCommand =
            new SubscriptionsCommand(subscriptions);

        handler.registerCommand(subscriptionsCommand);

        TelegramBot bot = new TelegramBot(handler, subscriptionsCommand);

        AlertNotifier notifier = new SubscriptionAlertNotifier(
            subscriptions, adminAuthService, bot::sendMessage
        );

        try (
                TelegramBotsLongPollingApplication botsApplication = new TelegramBotsLongPollingApplication();
                AlertScheduler alertScheduler = new AlertScheduler(
                        alertConfig,
                        () -> collectResourceSnapshot(metricsService, cpuMonitorService),
                        notifier
                )
        ) {
            botsApplication.registerBot(botToken, bot);
            alertScheduler.start();
            Runtime.getRuntime().addShutdownHook(new Thread(alertScheduler::close));

            System.out.println("Бот успешно запущен и слушает Telegram!");
            Thread.currentThread().join();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static ResourceSnapshot collectResourceSnapshot(
            SystemMetricsService metricsService,
            CpuMonitorService cpuMonitorService
    ) {
        double cpuLoad = metricsService.getCpuLoadPercent();
        if (cpuLoad < 0) {
            cpuLoad = cpuMonitorService.getSystemCpuLoadPercent();
        }

        RamMetrics ram = metricsService.getRamMetrics();
        double ramPercent = ram != null ? ram.physicalUsagePercent() : Double.NaN;
        double diskPercent = getDiskUsagePercent();

        return new ResourceSnapshot(cpuLoad, ramPercent, diskPercent);
    }

    private static double getDiskUsagePercent() {
        try {
            FileStore store = Files.getFileStore(Path.of(".").toAbsolutePath());
            long total = store.getTotalSpace();
            long usable = store.getUsableSpace();
            long used = Math.max(0L, total - usable);
            return total > 0 ? (used * 100.0) / total : Double.NaN;
        } catch (Exception e) {
            return Double.NaN;
        }
    }
}
