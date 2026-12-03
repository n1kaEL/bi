package com.bimbam.telegram;

public record TelegramUpdate(
        long updateId,
        long chatId,
        String username,
        String displayName,
        String text) {
}
