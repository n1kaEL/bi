package com.bimbam.commands;

import com.bimbam.database.UserRepository;
import com.bimbam.database.NicknameChangeResult;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramText;
import com.bimbam.telegram.TelegramUpdate;

public final class NicknameHandler implements CommandHandler {
    @Override
    public String command() {
        return "ник";
    }

    @Override
    public String description() {
        return "сменить ник: ник Новый ник";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        try {
            String text = update.text().trim();
            String normalized = text.toLowerCase(java.util.Locale.ROOT);
            String nickname;
            if (normalized.startsWith("мой ник ")) {
                nickname = text.substring("мой ник ".length()).trim();
            } else if (normalized.startsWith("ник ")) {
                nickname = text.substring("ник ".length()).trim();
            } else {
                nickname = "";
            }
            if (nickname.isEmpty()) {
                client.sendMessage(update.chatId(), "Пример: ник Алексей");
                return;
            }
            if (nickname.length() > 32) {
                client.sendMessage(update.chatId(), "Ник должен быть не длиннее 32 символов.");
                return;
            }
                if (!nickname.matches("[\\p{L}\\p{N}_. -]+")) {
                client.sendMessage(update.chatId(),
                    "Используйте буквы, цифры, пробел, точку, дефис или подчёркивание.");
                return;
                }
                NicknameChangeResult result = users.setDisplayName(update.userId(), nickname);
                switch (result) {
                case UPDATED -> client.sendMessage(update.chatId(),
                    "Ник изменён: " + TelegramText.bold(nickname), true);
                case TAKEN -> client.sendMessage(update.chatId(),
                    TelegramText.escape("Ник ") + "*" + TelegramText.escape(nickname)
                        + "* " + TelegramText.escape("уже занят. Придумайте другой."), true);
                case USER_NOT_FOUND -> client.sendMessage(update.chatId(),
                    "Сначала зарегистрируйтесь: старт");
                case INVALID -> client.sendMessage(update.chatId(), "Ник не может быть пустым.");
                }
        } catch (Exception exception) {
            client.sendMessage(update.chatId(), "Не удалось изменить ник.");
        }
    }
}
