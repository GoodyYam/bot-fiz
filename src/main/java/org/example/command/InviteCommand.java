package org.example.command;

import org.example.service.InviteService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.UUID;

public class InviteCommand implements PersonalCommand {
    private static final Logger log = LoggerFactory.getLogger(InviteCommand.class);

    private final InviteService inviteService;
    private final String botUsername;

    public InviteCommand(InviteService inviteService, String botUsername) {
        this.inviteService = inviteService;
        this.botUsername = botUsername;
    }

    @Override
    public String getName() {
        return "invite";
    }

    @Override
    public String getDescription() {
        return "Создать приглашение в команду";
    }

    @Override
    public String execute(CommandContext context, String[] args) {
        if (args.length != 0) {
            return "Использование: /invite";
        }

        try {
            UUID token = inviteService.createInvite(context.userId());

            String link = "https://t.me/" + botUsername + "?start=" + token;

            return """
                    Приглашение в команду создано.

                    %s

                    Срок действия: 24 часа.
                    Ссылку можно использовать только один раз.
                    """.formatted(link).trim();

        } catch (SecurityException e) {
            return "Недостаточно прав для создания приглашения.";
        } catch (SQLException e) {
            log.error("Ошибка создания приглашения", e);
            return "Не удалось создать приглашение. Попробуйте позже.";
        }
    }
}
