package com.bimbam.telegram;

public final class TelegramText {
    private TelegramText() {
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
