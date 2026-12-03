package com.bimbam.commands;

import com.bimbam.database.UserProfile;
import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramUpdate;

public final class BalanceHandler implements CommandHandler {
    @Override
    public String command() {
        return "баланс";
    }

    @Override
    public String description() {
        return "показать баланс";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        try {
            UserProfile profile = users.getProfile(update.chatId());
            client.sendMessage(update.chatId(), profile == null
                    ? "Сначала напишите: старт"
                    : "Баланс: " + profile.balance());
        } catch (Exception exception) {
            client.sendMessage(update.chatId(), "Не удалось проверить баланс.");
        }
    }
}
