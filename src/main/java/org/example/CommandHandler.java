package org.example;

import org.example.command.AboutCommand;
import org.example.command.AlertsCommand;
import org.example.command.AuthorCommand;
import org.example.command.CheckCommand;
import org.example.command.Command;
import org.example.command.CpuCommand;
import org.example.command.HelpCommand;
import org.example.command.RamCommand;
import org.example.command.ServiceCommand;
import org.example.command.StatusCommand;
import org.example.command.UptimeCommand;
import org.example.service.AdminAuthService;
import org.example.service.CpuMonitorService;
import org.example.service.DefaultSystemMetricsService;
import org.example.service.SystemMetricsService;
import org.example.service.model.AlertConfig;
import org.example.command.CommandContext;
import org.example.command.PersonalCommand;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

public class CommandHandler {
    private final Map<String, Command> commands = new LinkedHashMap<>();
    private final AdminAuthService adminAuthService;

    public CommandHandler() {
        this(new DefaultSystemMetricsService(), new AdminAuthService(), AlertConfig.defaults());
    }

    public CommandHandler(SystemMetricsService metricsService, AdminAuthService adminAuthService) {
        this(metricsService, adminAuthService, AlertConfig.defaults());
    }

    public CommandHandler(
            SystemMetricsService metricsService,
            AdminAuthService adminAuthService,
            AlertConfig alertConfig
    ) {
        this.adminAuthService = adminAuthService;
        registerCommand(new AuthorCommand());
        registerCommand(new AboutCommand());
        registerCommand(new RamCommand(metricsService));
        registerCommand(new CpuCommand());
        registerCommand(new UptimeCommand());
        registerCommand(new StatusCommand(metricsService, new CpuMonitorService()));
        registerCommand(new CheckCommand());
        registerCommand(new ServiceCommand());
        registerCommand(new AlertsCommand(alertConfig));

        registerCommand(new HelpCommand(commands, adminAuthService));
    }

    public void registerCommand(Command command) {
        commands.put(command.getName(), command);
    }

    public String handle(String rawInput, long userId) {
        return handle(rawInput, new CommandContext(userId, userId, true));
    }

    public String handle(String rawInput, CommandContext context) {
        if (rawInput == null || rawInput.isBlank()) {
            return "Пустой ввод.";
        }

        String[] parts = rawInput.trim().split("\\s+");
        String commandName = parts[0].replace("/", "");
        String[] args = Arrays.copyOfRange(parts, 1, parts.length);

        Command command = commands.get(commandName);

        if (command == null) {
            return "Неизвестная команда. Введите /help для списка команд.";
        }

        if (command instanceof PersonalCommand && !context.privateChat()) {
            return "Эта команда доступна только в личном чате с ботом.";
        }

        if (command.isPrivate() && !adminAuthService.isAdmin(context.userId())) {
            return "Отказ в доступе. Эта команда предназначена только для администраторов сервера.";
        }

        return command.execute(context, args);
    }
}
