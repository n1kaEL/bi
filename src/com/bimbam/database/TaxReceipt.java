package com.bimbam.database;

import java.time.LocalDate;

public record TaxReceipt(
        long telegramId,
        LocalDate taxDate,
        MembershipTier membershipTier,
        long taxRatePercent,
        long balanceBefore,
        long amount,
        long balanceAfter) {
}