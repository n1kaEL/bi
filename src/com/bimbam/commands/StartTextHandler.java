package com.bimbam.commands;

import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramUpdate;

public final class StartTextHandler implements CommandHandler {
    @Override
    public String command() {
        return "старт";
    }

    @Override
    public String description() {
        return "зарегистрироваться";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        try {
            String displayName = update.displayName();
            if (displayName == null || displayName.isBlank()) {
                displayName = update.username().isBlank()
                        ? "Пользователь" + update.userId()
                        : "@" + update.username();
            }
            users.registerOrUpdate(update.userId(), update.username(), displayName);
                String privateChatHint = update.chatId() == update.userId()
                    ? ""
                    : "\nДля личных налоговых квитанций сначала напишите боту в личные сообщения.";
            client.sendMessage(update.chatId(), "Регистрация завершена.\n"
                    + "Профиль — посмотреть профиль\n"
                    + "Бонус — получить бонус раз в 6 часов"
                    + privateChatHint);
        } catch (Exception exception) {
            client.sendMessage(update.chatId(), "Не удалось сохранить профиль.");
        }
    }
}
