package org.example.command;

public interface Command {
    String getName();

    String getDescription();

    String execute(String[] args);

    default String execute(CommandContext context, String[] args) {
        return execute(args);
    }

    default boolean isPrivate() {
        return true;
    }
}
