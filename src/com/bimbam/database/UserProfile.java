package com.bimbam.database;

public record UserProfile(
        long telegramId,
        String username,
        String displayName,
        String registeredAt,
        long balance,
        String lastBonusAt,
        String lastSeenAt) {
}
