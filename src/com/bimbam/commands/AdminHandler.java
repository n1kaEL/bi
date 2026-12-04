package com.bimbam.commands;

import com.bimbam.database.UserProfile;
import com.bimbam.database.MembershipTier;
import com.bimbam.database.NicknameChangeResult;
import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramText;
import com.bimbam.telegram.TelegramUpdate;

public final class AdminHandler implements CommandHandler {
    private static final long DEFAULT_ADMIN_ID = 8178505021L;
    private final long adminId = configuredAdminId();

    private static long configuredAdminId() {
        String value = System.getenv("BIMBAM_ADMIN_ID");
        return value == null || value.isBlank() ? DEFAULT_ADMIN_ID : Long.parseLong(value);
    }

    @Override
    public String command() {
        return "админ";
    }

    @Override
    public String description() {
        return "панель администратора";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        if (update.userId() != adminId) {
            client.sendMessage(update.chatId(), "*Доступ запрещён*", false);
            return;
        }

        String[] parts = update.text().trim().split("\\s+");
        if (parts.length < 2) {
            client.sendMessage(update.chatId(), """
                    *Админ-панель*

                    `админ статистика`
                    `админ профиль ID`
                    `админ баланс ID СУММА`
                    `админ добавить ID СУММА`
                    `админ снять ID СУММА`
                    `админ ник ID НОВЫЙ НИК`
                    `админ статус ID user|vip|premium`
                    `админ бонус ID`
                    """, false);
            return;
        }

        try {
            switch (parts[1].toLowerCase(java.util.Locale.ROOT)) {
                case "статистика" -> showStatistics(update, client, users);
                case "профиль" -> showProfile(update, client, users, parts);
                case "баланс", "добавить", "снять" -> changeBalance(update, client, users, parts);
                case "ник" -> changeNickname(update, client, users);
                case "статус" -> changeTier(update, client, users, parts);
                case "бонус" -> resetBonus(update, client, users, parts);
                default -> client.sendMessage(update.chatId(), "Неизвестная админ-команда.", false);
            }
        } catch (NumberFormatException exception) {
            client.sendMessage(update.chatId(), "ID и сумма должны быть целыми числами.", false);
        } catch (Exception exception) {
            client.sendMessage(update.chatId(), "Админ-команда не выполнена.", false);
        }
    }

    private void showStatistics(TelegramUpdate update, TelegramClient client, UserRepository users)
            throws Exception {
        client.sendMessage(update.chatId(), "*Статистика бота*\n"
                + "Пользователей: " + TelegramText.code(String.valueOf(users.getUserCount())) + "\n"
            + "Общий баланс: " + TelegramText.code(String.valueOf(users.getTotalBalance())) + "\n"
            + "Казна бота: " + TelegramText.code(String.valueOf(users.getBotBalance())), true);
    }

    private void showProfile(TelegramUpdate update, TelegramClient client, UserRepository users,
                             String[] parts) throws Exception {
        if (parts.length < 3) {
            client.sendMessage(update.chatId(), "Использование: админ профиль ID", false);
            return;
        }
        long userId = Long.parseLong(parts[2]);
        UserProfile profile = users.getProfile(userId);
        if (profile == null) {
            client.sendMessage(update.chatId(), "Пользователь не найден.", false);
            return;
        }
        client.sendMessage(update.chatId(), "*Профиль пользователя*\n"
                + "ID: " + TelegramText.code(String.valueOf(profile.telegramId())) + "\n"
                + "Ник: " + TelegramText.bold(profile.displayName()) + "\n"
                + "Username: " + TelegramText.code(profile.username()) + "\n"
                + "Статус: " + TelegramText.bold(profile.membershipTier().displayName()) + "\n"
                + "Баланс: " + TelegramText.bold(String.valueOf(profile.balance())) + "\n"
                + "Регистрация: " + TelegramText.code(TelegramText.formatDateTime(profile.registeredAt())), true);
    }

    private void changeBalance(TelegramUpdate update, TelegramClient client, UserRepository users,
                              String[] parts) throws Exception {
        if (parts.length < 4) {
            client.sendMessage(update.chatId(), "Использование: админ добавить ID СУММА", false);
            return;
        }
        long userId = Long.parseLong(parts[2]);
        long amount = Long.parseLong(parts[3]);
        boolean subtract = parts[1].equalsIgnoreCase("снять");
        boolean set = parts[1].equalsIgnoreCase("баланс");

        if (set) {
            if (amount < 0) {
                client.sendMessage(update.chatId(), "Баланс не может быть отрицательным.", false);
                return;
            }
            if (!users.setBalance(userId, amount)) {
                client.sendMessage(update.chatId(), "Пользователь не найден.", false);
                return;
            }
        } else {
            if (amount <= 0) {
                client.sendMessage(update.chatId(), "Сумма должна быть больше нуля.", false);
                return;
            }
            if (subtract) {
                UserProfile existing = users.getProfile(userId);
                if (existing != null && existing.balance() < amount) {
                    client.sendMessage(update.chatId(), "Недостаточно средств для списания.", false);
                    return;
                }
            }
            long balance = users.addBalance(userId,
                    subtract ? -amount : amount,
                    "admin " + (subtract ? "subtract" : "add"));
            if (balance < 0) {
                client.sendMessage(update.chatId(), "Пользователь не найден.", false);
                return;
            }
        }
        UserProfile profile = users.getProfile(userId);
        client.sendMessage(update.chatId(), "Баланс обновлён: "
            + TelegramText.bold(String.valueOf(profile.balance()))
            + TelegramText.escape(" балансов."), true);
    }

    private void changeNickname(TelegramUpdate update, TelegramClient client, UserRepository users)
            throws Exception {
        String[] parts = update.text().trim().split("\\s+", 4);
        if (parts.length < 4) {
            client.sendMessage(update.chatId(), "Использование: админ ник ID НОВЫЙ НИК", false);
            return;
        }
        long userId = Long.parseLong(parts[2]);
        String nickname = parts[3].trim();
        if (nickname.length() > 32) {
            client.sendMessage(update.chatId(), "Ник не может быть длиннее 32 символов.", false);
            return;
        }
        NicknameChangeResult result = users.setDisplayName(userId, nickname);
        switch (result) {
            case UPDATED -> client.sendMessage(update.chatId(), "Ник пользователя обновлён: "
                    + TelegramText.bold(nickname), true);
            case TAKEN -> client.sendMessage(update.chatId(), "Ник уже занят. Выберите другой.", false);
            case USER_NOT_FOUND -> client.sendMessage(update.chatId(), "Пользователь не найден.", false);
            case INVALID -> client.sendMessage(update.chatId(), "Некорректный ник.", false);
        }
    }

    private void resetBonus(TelegramUpdate update, TelegramClient client, UserRepository users,
                            String[] parts) throws Exception {
        if (parts.length < 3) {
            client.sendMessage(update.chatId(), "Использование: админ бонус ID", false);
            return;
        }
        long userId = Long.parseLong(parts[2]);
        client.sendMessage(update.chatId(), users.resetBonus(userId)
                ? "Бонус пользователя сброшен."
                : "Пользователь не найден.", false);
    }

    private void changeTier(TelegramUpdate update, TelegramClient client, UserRepository users,
                            String[] parts) throws Exception {
        if (parts.length < 4) {
            client.sendMessage(update.chatId(), "Использование: админ статус ID user|vip|premium", false);
            return;
        }
        long userId = Long.parseLong(parts[2]);
        MembershipTier tier;
        try {
            tier = MembershipTier.fromValue(parts[3]);
        } catch (IllegalArgumentException exception) {
            client.sendMessage(update.chatId(), "Статус должен быть user, vip или premium.", false);
            return;
        }
        if (!users.setMembershipTier(userId, tier)) {
            client.sendMessage(update.chatId(), "Пользователь не найден.", false);
            return;
        }
        client.sendMessage(update.chatId(), "Статус изменён: "
                + TelegramText.bold(tier.displayName()) + " (налог "
            + tier.taxRatePercent() + "%). Новая ставка действует со следующего сбора.", true);
    }
}
