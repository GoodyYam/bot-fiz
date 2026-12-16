package org.example;

import org.example.command.CommandContext;
import org.example.command.SubscriptionsCommand;
import org.example.service.model.AlertMetricType;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import java.sql.SQLException;
import java.util.ArrayList;

public class TelegramBot implements LongPollingSingleThreadUpdateConsumer {
    private final TelegramClient telegramClient =
        new OkHttpTelegramClient(System.getenv("BOT_TOKEN"));

    private final CommandHandler commandHandler;
    private final SubscriptionsCommand subscriptions;

    public TelegramBot(CommandHandler commandHandler,
                       SubscriptionsCommand subscriptions) {
        this.commandHandler = commandHandler;
        this.subscriptions = subscriptions;
    }

    @Override
    public void consume(Update update) {
        if (update.hasCallbackQuery()) {
            handleClick(update.getCallbackQuery());
            return;
        }

        var message = update.getMessage();

        if (message == null || !message.hasText() || message.getFrom() == null) {
            return;
        }

        long chatId = message.getChatId();
        long userId = message.getFrom().getId();

        var context = new CommandContext(
            userId, chatId, message.isUserMessage()
        );

        String text = commandHandler.handle(message.getText(), context);

        if (!SubscriptionsCommand.TITLE.equals(text)) {
            sendMessage(chatId, text);
            return;
        }

        try {
            telegramClient.execute(SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .replyMarkup(keyboard(userId))
                .build());

        } catch (SecurityException e) {
            sendMessage(chatId, "Сначала вступите в команду.");
        } catch (SQLException | TelegramApiException e) {
            sendMessage(chatId, "Не удалось открыть меню.");
        }
    }

    private InlineKeyboardMarkup keyboard(long userId) throws SQLException {
        var selected = subscriptions.getMetrics(userId);
        var rows = new ArrayList<InlineKeyboardRow>();

        for (AlertMetricType metric : AlertMetricType.values()) {
            boolean active = selected.contains(metric);

            var button = InlineKeyboardButton.builder()
                .text((active ? "✅ " : "⬜ ") + metric.name())
                .callbackData((active ? "sub:off:" : "sub:on:") + metric.name())
                .build();

            rows.add(new InlineKeyboardRow(button));
        }

        return InlineKeyboardMarkup.builder()
            .keyboard(rows)
            .build();
    }

    private void handleClick(CallbackQuery query) {
        String answer;

        try {
            if (!(query.getMessage() instanceof Message message)
                || !message.isUserMessage()
                || query.getFrom() == null
                || !query.getFrom().getId().equals(message.getChatId())) {

                answer = "Откройте меню в личном чате.";

            } else {
                long userId = query.getFrom().getId();

                boolean changed = subscriptions.apply(userId, query.getData());

                answer = changed ? "Сохранено" : "Уже установлено";

                telegramClient.execute(EditMessageText.builder()
                    .chatId(message.getChatId())
                    .messageId(message.getMessageId())
                    .text(SubscriptionsCommand.TITLE)
                    .replyMarkup(keyboard(userId))
                    .build());
            }

        } catch (SecurityException e) {
            answer = "Сначала вступите в команду.";
        } catch (IllegalArgumentException e) {
            answer = "Неизвестная кнопка.";
        } catch (SQLException | TelegramApiException e) {
            answer = "Проверьте выбор через /subscriptions";
        }

        try {
            telegramClient.execute(AnswerCallbackQuery.builder()
                .callbackQueryId(query.getId())
                .text(answer)
                .build());

        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    public void sendMessage(long chatId, String text) {
        try {
            telegramClient.execute(SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .build());

        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}
