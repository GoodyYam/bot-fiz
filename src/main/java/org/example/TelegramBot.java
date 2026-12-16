package org.example;

import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import org.example.command.CommandContext;

public class TelegramBot implements LongPollingSingleThreadUpdateConsumer {
    private final TelegramClient telegramClient = new OkHttpTelegramClient(System.getenv("BOT_TOKEN"));
    private final CommandHandler commandHandler;

    public TelegramBot(CommandHandler commandHandler) {
        this.commandHandler = commandHandler;
    }

    @Override
    public void consume(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        var message = update.getMessage();

        if (message.getFrom() == null) {
            return;
        }

        String messageText = message.getText();
        long chatId = message.getChatId();
        long userId = message.getFrom().getId();

        CommandContext context = new CommandContext(
            userId,
            chatId,
            message.isUserMessage()
        );

        String responseText = commandHandler.handle(messageText, context);

        sendMessage(chatId, responseText);
    }

    public void sendMessage(long chatId, String text) {
        SendMessage message = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .build();

        try {
            telegramClient.execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}
