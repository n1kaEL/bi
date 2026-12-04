package com.bimbam.telegram;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class TelegramText {
    private static final DateTimeFormatter DISPLAY_DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private TelegramText() {
    }

    public static String formatDateTime(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            return LocalDateTime.parse(value.replace(' ', 'T')).format(DISPLAY_DATE_TIME);
        } catch (DateTimeParseException exception) {
            return value;
        }
    }

    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder escaped = new StringBuilder();
        for (char character : value.toCharArray()) {
            if ("_*[]()~`>#+-=|{}.!\\".indexOf(character) >= 0) {
                escaped.append('\\');
            }
            escaped.append(character);
        }
        return escaped.toString();
    }

    public static String bold(String value) {
        return "*" + escape(value) + "*";
    }

    public static String italic(String value) {
        return "_" + escape(value) + "_";
    }

    public static String code(String value) {
        return "`" + escapeCode(value) + "`";
    }

    private static String escapeCode(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("`", "\\`");
    }
}
