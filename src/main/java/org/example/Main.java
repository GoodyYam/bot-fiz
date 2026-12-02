package org.example;

import org.example.service.AdminAuthService;
import org.example.service.AlertNotifier;
import org.example.service.AlertScheduler;
import org.example.service.CpuMonitorService;
import org.example.service.DefaultSystemMetricsService;
import org.example.service.SystemMetricsService;
import org.example.service.model.AlertConfig;
import org.example.service.model.RamMetrics;
import org.example.service.model.ResourceSnapshot;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;

import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        String botToken = System.getenv("BOT_TOKEN");
        if (botToken == null || botToken.isBlank()) {
            throw new IllegalStateException("Переменная окружения BOT_TOKEN не задана!");
        }

        SystemMetricsService metricsService = new DefaultSystemMetricsService();
        CpuMonitorService cpuMonitorService = new CpuMonitorService();
        AdminAuthService adminAuthService = new AdminAuthService();
        AlertConfig alertConfig = AlertConfig.defaults();

        CommandHandler handler = new CommandHandler(metricsService, adminAuthService, alertConfig);
        TelegramBot bot = new TelegramBot(handler);

        AlertNotifier notifier = message -> {
            for (Long adminId : adminAuthService.getAdminIds()) {
                bot.sendMessage(adminId, message);
            }
        };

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