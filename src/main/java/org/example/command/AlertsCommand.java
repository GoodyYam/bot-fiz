package org.example.command;

import org.example.service.model.AlertConfig;

import java.util.Locale;

public class AlertsCommand implements Command {
    private final AlertConfig config;

    public AlertsCommand(AlertConfig config) {
        this.config = config;
    }

    @Override
    public String getName() {
        return "alerts";
    }

    @Override
    public String getDescription() {
        return "Просмотр и настройка порогов авто-уведомлений (CPU, RAM, Disk)";
    }

    @Override
    public String execute(String[] args) {
        if (args == null || args.length == 0) {
            return formatStatus();
        }

        String action = args[0].toLowerCase(Locale.ROOT);
        try {
            return switch (action) {
                case "on" -> {
                    config.setEnabled(true);
                    yield "✅ Фоновые уведомления включены.\n\n" + formatStatus();
                }
                case "off" -> {
                    config.setEnabled(false);
                    yield "⏸ Фоновые уведомления отключены.";
                }
                case "cpu" -> {
                    double val = parseValue(args, "cpu");
                    config.setCpuThreshold(val);
                    yield String.format(Locale.US, "✅ Порог CPU обновлён: %.1f%%", val);
                }
                case "ram" -> {
                    double val = parseValue(args, "ram");
                    config.setRamThreshold(val);
                    yield String.format(Locale.US, "✅ Порог RAM обновлён: %.1f%%", val);
                }
                case "disk" -> {
                    double val = parseValue(args, "disk");
                    config.setDiskThreshold(val);
                    yield String.format(Locale.US, "✅ Порог Disk обновлён: %.1f%%", val);
                }
                case "cooldown" -> {
                    long sec = (long) parseValue(args, "cooldown");
                    config.setCooldownSeconds(sec);
                    yield String.format("✅ Cooldown обновлён: %d сек.", sec);
                }
                default -> usageMessage();
            };
        } catch (IllegalArgumentException e) {
            return "❌ Ошибка: " + e.getMessage() + "\n\n" + usageMessage();
        }
    }

    private double parseValue(String[] args, String param) {
        if (args.length < 2) {
            throw new IllegalArgumentException("Укажите значение для " + param);
        }
        try {
            return Double.parseDouble(args[1].replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + args[1] + "' не является числом");
        }
    }

    private String formatStatus() {
        return String.format(
                Locale.US,
                "🔔 Настройки алертов:\n" +
                        "• Статус: %s\n" +
                        "• Порог CPU: %.1f%%\n" +
                        "• Порог RAM: %.1f%%\n" +
                        "• Порог Disk: %.1f%%\n" +
                        "• Интервал опроса: %d сек.\n" +
                        "• Cooldown: %d сек.\n\n" +
                        "%s",
                config.isEnabled() ? "ВКЛ" : "ВЫКЛ",
                config.getCpuThreshold(),
                config.getRamThreshold(),
                config.getDiskThreshold(),
                config.getCheckIntervalSeconds(),
                config.getCooldownSeconds(),
                usageMessage()
        );
    }

    private String usageMessage() {
        return "Использование:\n" +
                "/alerts — текущие настройки\n" +
                "/alerts on | off — вкл/выкл мониторинг\n" +
                "/alerts cpu <1-100> — порог CPU\n" +
                "/alerts ram <1-100> — порог RAM\n" +
                "/alerts disk <1-100> — порог диска\n" +
                "/alerts cooldown <сек> — пауза между повторами";
    }
}