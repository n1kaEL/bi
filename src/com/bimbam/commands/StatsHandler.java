package com.bimbam.commands;

import com.bimbam.database.UserProfile;
import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramText;
import com.bimbam.telegram.TelegramUpdate;

public final class StatsHandler implements CommandHandler {
    @Override
    public String command() {
        return "статистика";
    }

    @Override
    public String description() {
        return "общая статистика сервиса";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        try {
            UserProfile profile = users.getProfile(update.userId());
            client.sendMessage(update.chatId(), "*Статистика сервиса*\n"
                    + "Пользователей: " + TelegramText.code(String.valueOf(users.getUserCount())) + "\n"
                    + "Общий баланс: " + TelegramText.code(String.valueOf(users.getTotalBalance())) + "\n"
                    + "Казна бота: " + TelegramText.code(String.valueOf(users.getBotBalance())) + "\n"
                    + "Ваш баланс: " + TelegramText.bold(profile == null
                    ? "0" : String.valueOf(profile.balance())), true);
        } catch (Exception exception) {
            client.sendMessage(update.chatId(), "Не удалось получить статистику.", false);
        }
    }
}
