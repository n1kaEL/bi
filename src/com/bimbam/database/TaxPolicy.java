package com.bimbam.database;

public final class TaxPolicy {
    public static final long EXEMPT_BELOW_BALANCE = 50;

    private TaxPolicy() {
    }

    public static long calculateDailyTax(long balance, MembershipTier tier) {
        if (balance < EXEMPT_BELOW_BALANCE) {
            return 0;
        }
        long rate = tier.taxRatePercent();
        return (balance / 100) * rate + (balance % 100) * rate / 100;
    }
}