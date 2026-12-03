package com.bimbam.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class BotConfig {
    private static final Path CONFIG_FILE = Path.of(
            System.getProperty("user.home"), ".config", "bimbam-bot.env");

    private BotConfig() {
    }

    public static String loadToken() throws IOException {
        String token = System.getenv("TELEGRAM_BOT_TOKEN");
        if (token != null && !token.isBlank()) {
            return token.trim();
        }

        if (!Files.exists(CONFIG_FILE)) {
            throw new IOException("Не найден токен. Создайте " + CONFIG_FILE
                    + " или задайте TELEGRAM_BOT_TOKEN.");
        }

        for (String line : Files.readAllLines(CONFIG_FILE, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("TELEGRAM_BOT_TOKEN=")) {
                String value = trimmed.substring("TELEGRAM_BOT_TOKEN=".length()).trim();
                if (value.length() >= 2
                        && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'")))) {
                    value = value.substring(1, value.length() - 1);
                }
                if (!value.isBlank()) {
                    return value;
                }
            }
        }

        throw new IOException("В файле " + CONFIG_FILE
                + " отсутствует строка TELEGRAM_BOT_TOKEN=...");
    }
}
