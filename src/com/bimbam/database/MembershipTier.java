package com.bimbam.database;

import java.util.Locale;

public enum MembershipTier {
    USER("Обычный", 8),
    VIP("VIP", 6),
    PREMIUM("Premium", 4);

    private final String displayName;
    private final long taxRatePercent;

    MembershipTier(String displayName, long taxRatePercent) {
        this.displayName = displayName;
        this.taxRatePercent = taxRatePercent;
    }

    public String displayName() {
        return displayName;
    }

    public long taxRatePercent() {
        return taxRatePercent;
    }

    public static MembershipTier fromValue(String value) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "user", "обычный", "пользователь" -> USER;
            case "vip" -> VIP;
            case "premium", "премиум" -> PREMIUM;
            default -> throw new IllegalArgumentException("Неизвестный статус: " + value);
        };
    }
}