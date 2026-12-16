package org.example.command;

import org.example.service.AdminAuthService;

import java.util.Map;

public class HelpCommand implements Command {
    private final Map<String, Command> commands;
    private final AdminAuthService adminAuthService;

    public HelpCommand(Map<String, Command> commands,
                       AdminAuthService adminAuthService) {
        this.commands = commands;
        this.adminAuthService = adminAuthService;
    }

    @Override
    public String getName() {
        return "help";
    }

    @Override
    public String getDescription() {
        return "Справка по командам: /help или /help <команда>";
    }

    @Override
    public boolean isPrivate() {
        return false;
    }

    @Override
    public String execute(String[] args) {
        return buildHelp(args, false, true);
    }

    @Override
    public String execute(CommandContext context, String[] args) {
        boolean isAdmin = adminAuthService.isAdmin(context.userId());

        return buildHelp(args, isAdmin, context.privateChat());
    }

    private boolean isAvailable(Command command, boolean isAdmin,
                                boolean privateChat) {
        if (command.isPrivate() && !isAdmin) {
            return false;
        }

        return !(command instanceof PersonalCommand) || privateChat;
    }

    private String buildHelp(String[] args, boolean isAdmin,
                             boolean privateChat) {
        if (args.length > 0) {
            String target = args[0].replace("/", "");
            Command command = commands.get(target);

            if (command != null && isAvailable(command, isAdmin, privateChat)) {
                return "/" + command.getName() + " — " + command.getDescription();
            }

            return "Команда /" + target + " не найдена.";
        }

        StringBuilder result = new StringBuilder("Список доступных команд:\n");

        for (Command command : commands.values()) {
            if (isAvailable(command, isAdmin, privateChat)) {
                result.append("/")
                    .append(command.getName())
                    .append(" — ")
                    .append(command.getDescription())
                    .append("\n");
            }
        }

        return result.toString().trim();
    }
}
