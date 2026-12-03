package com.bimbam.database;

import java.time.Duration;

public record BonusResult(boolean claimed, long balance, Duration remaining, String message) {
}
