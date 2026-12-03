package com.bimbam.commands;

import com.bimbam.database.BonusResult;
import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramUpdate;
import com.bimbam.telegram.TelegramText;

import java.time.Duration;

public final class BonusHandler implements CommandHandler {
    @Override
    public String command() {
        return "бонус";
    }

    @Override
    public String description() {
        return "получить бонус раз в 6 часов";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        try {
            BonusResult result = users.claimBonus(update.chatId());
            if (result.claimed()) {
                client.sendMessage(update.chatId(), "*Бонус получен* 🎁\n"
                        + "Начислено: " + TelegramText.bold("+100") + "\n"
                        + "Баланс: " + TelegramText.bold(String.valueOf(result.balance())), true);
            } else if (result.remaining().isNegative() || result.remaining().isZero()) {
                client.sendMessage(update.chatId(), result.message()
                        + " Баланс: " + result.balance());
            } else {
                Duration remaining = result.remaining();
                long hours = remaining.toHours();
                long minutes = (remaining.toMinutes() % 60);
                client.sendMessage(update.chatId(), "*Бонус недоступен*\n"
                        + "Следующий через " + TelegramText.code(hours + " ч " + minutes + " мин")
                        + "\nБаланс: " + TelegramText.bold(String.valueOf(result.balance())), true);
            }
        } catch (Exception exception) {
            client.sendMessage(update.chatId(), "Не удалось получить бонус.");
        }
    }
}
