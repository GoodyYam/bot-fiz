package org.example.command;

public record CommandContext(
    long userId,
    long chatId,
    boolean privateChat
) {
}
