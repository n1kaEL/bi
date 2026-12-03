package com.bimbam.commands;

import com.bimbam.database.UserProfile;
import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramUpdate;
import com.bimbam.telegram.TelegramText;

import java.util.List;

public final class TopHandler implements CommandHandler {
    @Override
    public String command() {
        return "топ";
    }

    @Override
    public String description() {
        return "топ пользователей по балансу";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        try {
            List<UserProfile> profiles = users.getTopUsers(10);
            if (profiles.isEmpty()) {
                client.sendMessage(update.chatId(), "Пользователей пока нет.");
                return;
            }
            StringBuilder result = new StringBuilder("*Топ пользователей*\n");
            int position = 1;
            for (UserProfile profile : profiles) {
                result.append("\n").append(TelegramText.escape(position++ + ". "))
                    .append(TelegramText.bold(profile.displayName()))
                        .append(" — ").append(TelegramText.code(String.valueOf(profile.balance())));
            }
            client.sendMessage(update.chatId(), result.toString(), true);
        } catch (Exception exception) {
            client.sendMessage(update.chatId(), "Не удалось получить топ.");
        }
    }
}
