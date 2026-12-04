package com.bimbam;

import com.bimbam.commands.AdminHandler;
import com.bimbam.commands.BalanceHandler;
import com.bimbam.commands.BonusHandler;
import com.bimbam.commands.CommandRegistry;
import com.bimbam.commands.HelpTextHandler;
import com.bimbam.commands.NicknameHandler;
import com.bimbam.commands.ProfileHandler;
import com.bimbam.commands.StartTextHandler;
import com.bimbam.commands.StatsHandler;
import com.bimbam.commands.TopHandler;
import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramUpdate;
import com.bimbam.telegram.TelegramUpdateParser;

import java.io.IOException;
import java.sql.SQLException;

public final class BotApplication {
    private final TelegramClient client;
    private final TelegramUpdateParser parser;
    private final CommandRegistry registry;
    private final UserRepository users;

    public BotApplication(String token) throws Exception {
        client = new TelegramClient(token);
        parser = new TelegramUpdateParser();
        users = new UserRepository();
        registry = new CommandRegistry();

        StartTextHandler start = new StartTextHandler();
        ProfileHandler profile = new ProfileHandler();
        BalanceHandler balance = new BalanceHandler();
        BonusHandler bonus = new BonusHandler();
        NicknameHandler nickname = new NicknameHandler();
        TopHandler top = new TopHandler();
        StatsHandler stats = new StatsHandler();

        registry.register(start);
        registry.register(profile);
        registry.register(balance);
        registry.register(bonus);
        registry.register(nickname);
        registry.register(top);
        registry.register(stats);
        registry.register(new AdminHandler());
        registry.register(new HelpTextHandler(registry));

        registry.registerAlias("привет", start);
        registry.registerAlias("мой ник", nickname);
        registry.registerAlias("команды", new HelpTextHandler(registry));
        registry.registerAlias("мой профиль", profile);
        registry.registerAlias("мой баланс", balance);
        registry.registerAlias("я", profile);
        registry.registerAlias("про меня", profile);
    }

    public void run() throws InterruptedException {
        long offset = 0;
        System.out.println("Бот запущен. Для остановки нажмите Ctrl+C.");

        while (!Thread.currentThread().isInterrupted()) {
            collectDailyTaxesIfDue();
            try {
                String responseBody = client.getUpdates(offset);
                for (TelegramUpdate update : parser.parse(responseBody)) {
                    if (update.updateId() >= offset) {
                        offset = update.updateId() + 1;
                    }
                    try {
                        users.updateExistingUser(update.userId(), update.username());
                    } catch (Exception ignored) {
                    }
                    registry.dispatch(update, client, users);
                }
            } catch (IOException exception) {
                System.err.println("Ошибка сети Telegram: " + exception.getMessage());
                Thread.sleep(3000);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void collectDailyTaxesIfDue() {
        try {
            long collected = users.collectDailyTaxes();
            if (collected > 0) {
                System.out.println("Ежедневный налог поступил в казну: " + collected);
            }
        } catch (SQLException exception) {
            System.err.println("Не удалось собрать ежедневный налог: " + exception.getMessage());
        }
    }
}
