package com.bimbam.commands;

import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramText;
import com.bimbam.telegram.TelegramUpdate;

import java.util.LinkedHashMap;
import java.util.Map;

public final class CommandRegistry {
    private final Map<String, CommandHandler> handlers = new LinkedHashMap<>();

    public CommandRegistry register(CommandHandler handler) {
        handlers.put(normalize(handler.command()), handler);
        return this;
    }

    public CommandRegistry registerAlias(String alias, CommandHandler handler) {
        handlers.put(normalize(alias), handler);
        return this;
    }

    public void dispatch(TelegramUpdate update, TelegramClient client, UserRepository users) {
        String text = update.text().trim();
        String normalizedText = normalize(text);
        String commandToken = text.split("\\s+", 2)[0];
        String command = normalize(commandToken);
        CommandHandler handler = null;

        for (String alias : handlers.keySet()) {
            if (normalizedText.equals(alias)
                    || normalizedText.startsWith(alias + " ")) {
                if (handler == null || alias.length() > normalize(handler.command()).length()) {
                    handler = handlers.get(alias);
                }
            }
        }

        if (handler == null) {
            handler = handlers.get(command);
        }

        if (handler != null) {
            handler.handle(update, client, users);
        } else {
            client.sendMessage(update.chatId(), "Неизвестная команда. Напишите: помощь");
        }
    }

    public String helpText() {
        StringBuilder help = new StringBuilder("*Команды бота*\n");
        java.util.LinkedHashSet<String> shown = new java.util.LinkedHashSet<>();
        for (CommandHandler handler : handlers.values()) {
            if (shown.add(handler.command())) {
                help.append("\n• ")
                    .append(TelegramText.code(handler.command()))
                    .append(" — ")
                    .append(TelegramText.escape(handler.description()));
            }
        }
        help.append("\n\n").append(TelegramText.escape("Алиасы работают без регистра и слэша."));
        return help.toString();
    }

    private static String normalize(String value) {
        return value.trim()
                .replaceAll("\\s+", " ")
                .replace('Ё', 'Е')
                .replace('ё', 'е')
                .toLowerCase(java.util.Locale.ROOT);
    }
}
