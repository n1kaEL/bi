package com.bimbam.commands;

import com.bimbam.database.UserProfile;
import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramUpdate;
import com.bimbam.telegram.TelegramText;

public final class ProfileHandler implements CommandHandler {
    @Override
    public String command() {
        return "профиль";
    }

    @Override
    public String description() {
        return "посмотреть профиль и баланс";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        try {
            UserProfile profile = users.getProfile(update.userId());
            if (profile == null) {
                client.sendMessage(update.chatId(), "Профиль не найден. Напишите: старт");
                return;
            }
            String username = profile.username() == null || profile.username().isBlank()
                    ? "не указан"
                    : "@" + profile.username();
            client.sendMessage(update.chatId(), "*Профиль*\n\n"
                    + "Ник: " + TelegramText.bold(profile.displayName()) + "\n"
                    + "Telegram: " + TelegramText.code(username) + "\n"
                    + "ID: " + TelegramText.code(String.valueOf(profile.telegramId())) + "\n"
                    + "Статус: " + TelegramText.bold(profile.membershipTier().displayName())
                    + TelegramText.escape(" (налог " + profile.membershipTier().taxRatePercent() + "%)") + "\n"
                    + "Баланс: " + TelegramText.bold(String.valueOf(profile.balance())) + "\n"
                    + "Регистрация: " + TelegramText.code(TelegramText.formatDateTime(profile.registeredAt())), true);
        } catch (Exception exception) {
            client.sendMessage(update.chatId(), "Не удалось открыть профиль.");
        }
    }
}
