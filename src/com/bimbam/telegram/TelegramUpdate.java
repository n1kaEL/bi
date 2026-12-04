package com.bimbam.telegram;

public record TelegramUpdate(
        long updateId,
        long chatId,
        long userId,
        String username,
        String displayName,
        String text) {
}
