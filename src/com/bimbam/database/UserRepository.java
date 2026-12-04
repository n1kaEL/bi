package com.bimbam.database;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class UserRepository implements AutoCloseable {
    private static final Duration BONUS_INTERVAL = Duration.ofHours(6);
    private static final long BONUS_AMOUNT = 100;
    private final Connection connection;

    public UserRepository() throws Exception {
        Class.forName("org.sqlite.JDBC");
        Path dataDirectory = Path.of(System.getProperty("user.home"), ".local", "share", "bimbam-bot");
        Files.createDirectories(dataDirectory);
        connection = DriverManager.getConnection("jdbc:sqlite:" + dataDirectory.resolve("users.db"));
        createTables();
    }

    private void createTables() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS users (
                        telegram_id INTEGER PRIMARY KEY,
                        username TEXT,
                        display_name TEXT,
                        nickname_key TEXT,
                        membership_tier TEXT NOT NULL DEFAULT 'USER',
                        registered_at TEXT NOT NULL,
                        balance INTEGER NOT NULL DEFAULT 0,
                        last_bonus_at TEXT,
                        last_seen_at TEXT NOT NULL
                    )
                    """);
                    ensureNicknameColumn(statement);
                    ensureMembershipTierColumn(statement);
                    migrateNicknames();
                    statement.executeUpdate("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_nickname_key "
                        + "ON users(nickname_key)");
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        telegram_id INTEGER NOT NULL,
                        amount INTEGER NOT NULL,
                        reason TEXT NOT NULL,
                        created_at TEXT NOT NULL,
                        FOREIGN KEY (telegram_id) REFERENCES users(telegram_id)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS bot_account (
                        id INTEGER PRIMARY KEY CHECK (id = 1),
                        balance INTEGER NOT NULL DEFAULT 0
                    )
                    """);
            statement.executeUpdate("INSERT OR IGNORE INTO bot_account (id, balance) VALUES (1, 0)");
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS tax_collections (
                        tax_date TEXT PRIMARY KEY,
                        total_amount INTEGER NOT NULL,
                        collected_at TEXT NOT NULL
                    )
                    """);
        }
    }

    private void ensureNicknameColumn(Statement statement) throws SQLException {
        boolean found = false;
        try (ResultSet columns = statement.executeQuery("PRAGMA table_info(users)")) {
            while (columns.next()) {
                if ("nickname_key".equals(columns.getString("name"))) {
                    found = true;
                    break;
                }
            }
        }
        if (!found) {
            statement.executeUpdate("ALTER TABLE users ADD COLUMN nickname_key TEXT");
        }
    }

    private void ensureMembershipTierColumn(Statement statement) throws SQLException {
        boolean found = false;
        try (ResultSet columns = statement.executeQuery("PRAGMA table_info(users)")) {
            while (columns.next()) {
                if ("membership_tier".equals(columns.getString("name"))) {
                    found = true;
                    break;
                }
            }
        }
        if (!found) {
            statement.executeUpdate(
                    "ALTER TABLE users ADD COLUMN membership_tier TEXT NOT NULL DEFAULT 'USER'");
        }
    }

    private void migrateNicknames() throws SQLException {
        List<NicknameEntry> entries = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT telegram_id, display_name FROM users ORDER BY registered_at, telegram_id")) {
            while (result.next()) {
                entries.add(new NicknameEntry(result.getLong("telegram_id"),
                        result.getString("display_name")));
            }
        }

        Set<String> usedKeys = new HashSet<>();
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE users SET display_name = ?, nickname_key = ? WHERE telegram_id = ?")) {
            for (NicknameEntry entry : entries) {
                String original = cleanNickname(entry.displayName());
                if (!validNickname(original)) {
                    original = "Пользователь " + entry.telegramId();
                } else {
                    original = truncateNickname(original, 32);
                }
                String candidate = original;
                int suffix = 2;
                while (!usedKeys.add(nicknameKey(candidate))) {
                    String ending = " " + suffix++;
                    candidate = truncateNickname(original, 32 - ending.length()) + ending;
                }
                update.setString(1, candidate);
                update.setString(2, nicknameKey(candidate));
                update.setLong(3, entry.telegramId());
                update.executeUpdate();
            }
        }
    }

    private record NicknameEntry(long telegramId, String displayName) {
    }

    private static String cleanNickname(String nickname) {
        return nickname == null ? "" : nickname.trim().replaceAll("\\s+", " ");
    }

    private static boolean validNickname(String nickname) {
        return nickname != null && nickname.length() <= 32
                && nickname.matches("[\\p{L}\\p{N}_. -]+");
    }

    private static String nicknameKey(String nickname) {
        return Normalizer.normalize(cleanNickname(nickname), Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT);
    }

    private static String truncateNickname(String nickname, int maxLength) {
        return nickname.length() <= maxLength ? nickname : nickname.substring(0, maxLength).trim();
    }

    private String findAvailableNickname(long telegramId, String requested) throws SQLException {
        String base = cleanNickname(requested);
        if (!validNickname(base)) {
            base = "Пользователь " + telegramId;
        }
        String candidate = truncateNickname(base, 32);
        int suffix = 2;
        while (nicknameTaken(telegramId, nicknameKey(candidate))) {
            String ending = " (" + suffix++ + ")";
            candidate = truncateNickname(base, 32 - ending.length()) + ending;
        }
        return candidate;
    }

    private boolean nicknameTaken(long telegramId, String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM users WHERE nickname_key = ? AND telegram_id <> ? LIMIT 1")) {
            statement.setString(1, key);
            statement.setLong(2, telegramId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public synchronized void registerOrUpdate(long telegramId, String username, String displayName) throws SQLException {
        String now = Timestamp.from(Instant.now()).toString();
        String uniqueDisplayName = findAvailableNickname(telegramId, displayName);
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO users
                    (telegram_id, username, display_name, nickname_key, registered_at, balance, last_seen_at)
                VALUES (?, ?, ?, ?, ?, 0, ?)
                ON CONFLICT(telegram_id) DO UPDATE SET
                    username = excluded.username,
                    last_seen_at = excluded.last_seen_at
                """)) {
            statement.setLong(1, telegramId);
            statement.setString(2, username);
            statement.setString(3, uniqueDisplayName);
            statement.setString(4, nicknameKey(uniqueDisplayName));
            statement.setString(5, now);
            statement.setString(6, now);
            statement.executeUpdate();
        }
    }

    public synchronized void updateExistingUser(long telegramId, String username) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE users SET username = ?, last_seen_at = ? WHERE telegram_id = ?")) {
            statement.setString(1, username);
            statement.setString(2, Timestamp.from(Instant.now()).toString());
            statement.setLong(3, telegramId);
            statement.executeUpdate();
        }
    }

    public synchronized List<TaxReceipt> collectDailyTaxes() throws SQLException {
        LocalDate today = LocalDate.now();
        String collectedAt = Timestamp.from(Instant.now()).toString();
        connection.setAutoCommit(false);
        try {
            LocalDate firstDate;
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery(
                         "SELECT MAX(tax_date) AS last_tax_date FROM tax_collections")) {
                String lastTaxDate = result.next() ? result.getString("last_tax_date") : null;
                firstDate = lastTaxDate == null ? today : LocalDate.parse(lastTaxDate).plusDays(1);
            }

            List<TaxReceipt> receipts = new ArrayList<>();
            for (LocalDate taxDate = firstDate; !taxDate.isAfter(today); taxDate = taxDate.plusDays(1)) {
                receipts.addAll(collectTaxesForDate(taxDate, collectedAt));
            }

            connection.commit();
            return List.copyOf(receipts);
        } catch (SQLException | RuntimeException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private List<TaxReceipt> collectTaxesForDate(LocalDate taxDate, String collectedAt) throws SQLException {
        String taxDateText = taxDate.toString();
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT OR IGNORE INTO tax_collections (tax_date, total_amount, collected_at)
                VALUES (?, 0, ?)
                """)) {
            statement.setString(1, taxDateText);
            statement.setString(2, collectedAt);
            if (statement.executeUpdate() == 0) {
                return List.of();
            }
        }

        List<TaxEntry> entries = new ArrayList<>();
        long totalTax = 0;
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT telegram_id, balance, membership_tier FROM users WHERE balance > 0")) {
            while (result.next()) {
                long balance = result.getLong("balance");
                MembershipTier tier = MembershipTier.fromValue(result.getString("membership_tier"));
                long tax = TaxPolicy.calculateDailyTax(balance, tier);
                if (tax > 0) {
                    totalTax = Math.addExact(totalTax, tax);
                    entries.add(new TaxEntry(result.getLong("telegram_id"), balance, tier, tax));
                }
            }
        }

        List<TaxReceipt> receipts = new ArrayList<>();
        try (PreparedStatement update = connection.prepareStatement(
                     "UPDATE users SET balance = balance - ? WHERE telegram_id = ? AND balance >= ?");
             PreparedStatement transaction = connection.prepareStatement("""
                     INSERT INTO transactions (telegram_id, amount, reason, created_at)
                     VALUES (?, ?, 'daily tax', ?)
                     """)) {
            for (TaxEntry entry : entries) {
                update.setLong(1, entry.amount());
                update.setLong(2, entry.telegramId());
                update.setLong(3, entry.amount());
                if (update.executeUpdate() != 1) {
                    throw new SQLException("Не удалось списать ежедневный налог пользователя.");
                }
                transaction.setLong(1, entry.telegramId());
                transaction.setLong(2, -entry.amount());
                transaction.setString(3, collectedAt);
                transaction.executeUpdate();
                receipts.add(new TaxReceipt(entry.telegramId(), taxDate, entry.tier(),
                    entry.tier().taxRatePercent(), entry.balanceBefore(), entry.amount(),
                    entry.balanceBefore() - entry.amount()));
            }
        }

        long currentBotBalance;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT balance FROM bot_account WHERE id = 1");
             ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
                throw new SQLException("Не найдена казна бота.");
            }
            currentBotBalance = result.getLong("balance");
        }
        long newBotBalance = Math.addExact(currentBotBalance, totalTax);
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE bot_account SET balance = ? WHERE id = 1");
             PreparedStatement collection = connection.prepareStatement(
                     "UPDATE tax_collections SET total_amount = ? WHERE tax_date = ?")) {
            update.setLong(1, newBotBalance);
            update.executeUpdate();
            collection.setLong(1, totalTax);
            collection.setString(2, taxDateText);
            collection.executeUpdate();
        }

        return receipts;
    }

    private record TaxEntry(long telegramId, long balanceBefore, MembershipTier tier, long amount) {
    }

    public synchronized long getBotBalance() throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT balance FROM bot_account WHERE id = 1");
             ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
                throw new SQLException("Не найдена казна бота.");
            }
            return result.getLong("balance");
        }
    }

    public synchronized long getTotalTaxPaid(long telegramId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COALESCE(-SUM(amount), 0) AS total
                FROM transactions
                WHERE telegram_id = ? AND reason = 'daily tax'
                """)) {
            statement.setLong(1, telegramId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong("total") : 0;
            }
        }
    }

    public synchronized boolean setMembershipTier(long telegramId, MembershipTier tier) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE users SET membership_tier = ? WHERE telegram_id = ?")) {
            statement.setString(1, tier.name());
            statement.setLong(2, telegramId);
            return statement.executeUpdate() > 0;
        }
    }

    public synchronized BonusResult claimBonus(long telegramId) throws SQLException {
        Instant now = Instant.now();
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT balance, last_bonus_at FROM users WHERE telegram_id = ?")) {
            select.setLong(1, telegramId);
            try (ResultSet result = select.executeQuery()) {
                if (!result.next()) {
                    return new BonusResult(false, 0, Duration.ZERO, "Пользователь не найден.");
                }

                String lastBonusText = result.getString("last_bonus_at");
                long balance = result.getLong("balance");
                if (lastBonusText != null) {
                    Instant lastBonus = Timestamp.valueOf(lastBonusText).toInstant();
                    Duration elapsed = Duration.between(lastBonus, now);
                    if (elapsed.compareTo(BONUS_INTERVAL) < 0) {
                        Duration remaining = BONUS_INTERVAL.minus(elapsed);
                        return new BonusResult(false, balance, remaining, "Бонус пока недоступен.");
                    }
                }

                connection.setAutoCommit(false);
                try (PreparedStatement update = connection.prepareStatement("""
                        UPDATE users SET balance = balance + ?, last_bonus_at = ?
                        WHERE telegram_id = ?
                        """);
                     PreparedStatement transaction = connection.prepareStatement("""
                        INSERT INTO transactions (telegram_id, amount, reason, created_at)
                        VALUES (?, ?, '6-hour bonus', ?)
                        """)) {
                    update.setLong(1, BONUS_AMOUNT);
                    update.setString(2, Timestamp.from(now).toString());
                    update.setLong(3, telegramId);
                    update.executeUpdate();

                    transaction.setLong(1, telegramId);
                    transaction.setLong(2, BONUS_AMOUNT);
                    transaction.setString(3, Timestamp.from(now).toString());
                    transaction.executeUpdate();
                    connection.commit();
                    return new BonusResult(true, balance + BONUS_AMOUNT, BONUS_INTERVAL,
                            "Бонус получен.");
                } catch (SQLException exception) {
                    connection.rollback();
                    throw exception;
                } finally {
                    connection.setAutoCommit(true);
                }
            }
        }
    }

    public synchronized UserProfile getProfile(long telegramId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                  SELECT telegram_id, username, display_name, membership_tier, registered_at, balance,
                       last_bonus_at, last_seen_at
                FROM users WHERE telegram_id = ?
                """)) {
            statement.setLong(1, telegramId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return new UserProfile(
                        result.getLong("telegram_id"),
                        result.getString("username"),
                        result.getString("display_name"),
                        MembershipTier.fromValue(result.getString("membership_tier")),
                        result.getString("registered_at"),
                        result.getLong("balance"),
                        result.getString("last_bonus_at"),
                        result.getString("last_seen_at"));
            }
        }
    }

    public synchronized NicknameChangeResult setDisplayName(long telegramId, String displayName)
            throws SQLException {
        String cleaned = cleanNickname(displayName);
        if (!validNickname(cleaned)) {
            return NicknameChangeResult.INVALID;
        }
        String key = nicknameKey(cleaned);
        if (nicknameTaken(telegramId, key)) {
            return NicknameChangeResult.TAKEN;
        }
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE users SET display_name = ?, nickname_key = ?, last_seen_at = ?
                WHERE telegram_id = ?
                """)) {
            statement.setString(1, cleaned);
            statement.setString(2, key);
            statement.setString(3, Timestamp.from(Instant.now()).toString());
            statement.setLong(4, telegramId);
            return statement.executeUpdate() == 0
                    ? NicknameChangeResult.USER_NOT_FOUND
                    : NicknameChangeResult.UPDATED;
        }
    }

    public synchronized List<UserProfile> getTopUsers(int limit) throws SQLException {
        List<UserProfile> users = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                  SELECT telegram_id, username, display_name, membership_tier, registered_at, balance,
                       last_bonus_at, last_seen_at
                FROM users ORDER BY balance DESC, registered_at ASC LIMIT ?
                """)) {
            statement.setInt(1, limit);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    users.add(new UserProfile(
                            result.getLong("telegram_id"),
                            result.getString("username"),
                            result.getString("display_name"),
                            MembershipTier.fromValue(result.getString("membership_tier")),
                            result.getString("registered_at"),
                            result.getLong("balance"),
                            result.getString("last_bonus_at"),
                            result.getString("last_seen_at")));
                }
            }
        }
        return users;
    }

    public synchronized long addBalance(long telegramId, long amount, String reason) throws SQLException {
        connection.setAutoCommit(false);
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE users SET balance = balance + ?, last_seen_at = ? WHERE telegram_id = ?");
             PreparedStatement transaction = connection.prepareStatement("""
                     INSERT INTO transactions (telegram_id, amount, reason, created_at)
                     VALUES (?, ?, ?, ?)
                     """);
             PreparedStatement select = connection.prepareStatement(
                     "SELECT balance FROM users WHERE telegram_id = ?")) {
            String now = Timestamp.from(Instant.now()).toString();
            update.setLong(1, amount);
            update.setString(2, now);
            update.setLong(3, telegramId);
            int changed = update.executeUpdate();
            if (changed == 0) {
                connection.rollback();
                return -1;
            }

            transaction.setLong(1, telegramId);
            transaction.setLong(2, amount);
            transaction.setString(3, reason);
            transaction.setString(4, now);
            transaction.executeUpdate();

            select.setLong(1, telegramId);
            try (ResultSet result = select.executeQuery()) {
                result.next();
                long balance = result.getLong("balance");
                connection.commit();
                return balance;
            }
        } catch (SQLException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    public synchronized boolean resetBonus(long telegramId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE users SET last_bonus_at = NULL WHERE telegram_id = ?")) {
            statement.setLong(1, telegramId);
            return statement.executeUpdate() > 0;
        }
    }

    public synchronized boolean setBalance(long telegramId, long balance) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE users SET balance = ?, last_seen_at = ? WHERE telegram_id = ?")) {
            statement.setLong(1, balance);
            statement.setString(2, Timestamp.from(Instant.now()).toString());
            statement.setLong(3, telegramId);
            return statement.executeUpdate() > 0;
        }
    }

    public synchronized long getUserCount() throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) AS count FROM users")) {
            return result.next() ? result.getLong("count") : 0;
        }
    }

    public synchronized long getTotalBalance() throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COALESCE(SUM(balance), 0) AS total FROM users")) {
            return result.next() ? result.getLong("total") : 0;
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
