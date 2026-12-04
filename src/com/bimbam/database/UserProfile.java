package com.bimbam.database;

public record UserProfile(
        long telegramId,
        String username,
        String displayName,
        MembershipTier membershipTier,
        String registeredAt,
        long balance,
        String lastBonusAt,
        String lastSeenAt) {
}
