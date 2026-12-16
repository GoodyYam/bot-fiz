package org.example.command;

import org.example.service.InviteService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.UUID;

public class StartCommand implements PersonalCommand {
    private static final Logger log = LoggerFactory.getLogger(StartCommand.class);

    private final InviteService inviteService;

    public StartCommand(InviteService inviteService) {
        this.inviteService = inviteService;
    }

    @Override
    public String getName() {
        return "start";
    }

    @Override
    public String getDescription() {
        return "Запустить бота или принять приглашение";
    }

    @Override
    public boolean isPrivate() {
        return false;
    }

    @Override
    public String execute(CommandContext context, String[] args) {
        if (args.length == 0) {
            return """
                    Добро пожаловать!

                    Я помогаю отслеживать состояние сервера.

                    Для вступления в команду получите приглашение
                    у администратора.

                    /help — список команд.
                    """.trim();
        }

        if (args.length != 1) {
            return "Некорректная ссылка-приглашение.";
        }

        try {
            UUID token = UUID.fromString(args[0]);

            if (!token.toString().equalsIgnoreCase(args[0])) {
                return "Некорректная ссылка-приглашение.";
            }

            InviteService.JoinResult result = inviteService.joinTeam(
                token,
                context.userId(),
                context.chatId()
            );

            return switch (result) {
                case SUCCESS -> "Вы успешно вступили в команду!";
                case ALREADY_MEMBER -> "Вы уже состоите в команде.";
                case INVALID_INVITE -> "Приглашение недействительно или истекло.";
            };

        } catch (IllegalArgumentException e) {
            return "Некорректная ссылка-приглашение.";
        } catch (SQLException e) {
            log.error("Ошибка вступления в команду", e);
            return "Не удалось вступить в команду. Попробуйте позже.";
        }
    }
}
