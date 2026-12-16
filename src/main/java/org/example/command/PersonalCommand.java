package org.example.command;

public interface PersonalCommand extends Command {

    @Override
    default String execute(String[] args) {
        throw new IllegalStateException("Отсутствует контекст пользователя");
    }

    @Override
    String execute(CommandContext context, String[] args);
}
