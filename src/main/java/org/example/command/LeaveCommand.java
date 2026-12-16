package org.example.command;

import org.example.service.TeamService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;

public class LeaveCommand implements PersonalCommand {
    private static final Logger log = LoggerFactory.getLogger(LeaveCommand.class);

    private final TeamService teamService;

    public LeaveCommand(TeamService teamService) {
        this.teamService = teamService;
    }

    @Override
    public String getName() {
        return "leave";
    }

    @Override
    public String getDescription() {
        return "Покинуть команду и удалить свои подписки";
    }

    @Override
    public boolean isPrivate() {
        return false;
    }

    @Override
    public String execute(CommandContext context, String[] args) {
        if (args.length != 1 || !args[0].equalsIgnoreCase("confirm")) {
            return """
                    При выходе из команды все ваши подписки будут удалены.

                    Для подтверждения введите /leave confirm
                    """.trim();
        }

        try {
            if (teamService.leaveTeam(context.userId())) {
                return "Вы покинули команду. Ваши подписки удалены.";
            }

            return "Вы не состоите в команде.";

        } catch (SQLException e) {
            log.error("Ошибка выхода из команды", e);
            return "Не удалось выйти из команды. Попробуйте позже.";
        }
    }
}
