package de.naturia.economy;

import de.naturia.NaturiaPlugin;
import de.naturia.db.Database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * Wirtschaft. Der Speicher im RAM ist maßgeblich; jede Änderung wird unter einem
 * gemeinsamen Lock durchgeführt (kein Dupen durch parallele Zugriffe) und danach
 * in der richtigen Reihenfolge in die Datenbank geschrieben. Beträge werden als
 * ganze Cent-Werte (long) gespeichert, nicht als Kommazahl.
 */
public final class EconomyManager {

    public enum Result { OK, NO_ACCOUNT, INSUFFICIENT, INVALID }

    public record Snap(UUID id, String name, long balance) {}

    public record Tx(UUID from, UUID to, long amount, String type, String note) {}

    public record TxRow(long timestamp, UUID from, UUID to, long amount, String type, String note) {}

    /** 1 Billion Coins in Cent. */
    public static final long MAX_BALANCE = 100_000_000_000_000L;

    private final NaturiaPlugin plugin;
    private final Database db;
    private final Object lock = new Object();
    private final Map<UUID, Long> balances = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();

    public EconomyManager(NaturiaPlugin plugin, Database db) {
        this.plugin = plugin;
        this.db = db;
    }

    public void load() throws SQLException {
        db.sync(c -> {
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT uuid, name, balance FROM accounts")) {
                synchronized (lock) {
                    while (rs.next()) {
                        UUID id = UUID.fromString(rs.getString(1));
                        names.put(id, rs.getString(2));
                        balances.put(id, rs.getLong(3));
                    }
                }
            }
            return null;
        });
        plugin.getLogger().info(balances.size() + " Konten geladen.");
    }

    // ------------------------------------------------------------------ Abfragen

    public boolean hasAccount(UUID id) {
        synchronized (lock) {
            return balances.containsKey(id);
        }
    }

    public long balance(UUID id) {
        synchronized (lock) {
            return balances.getOrDefault(id, 0L);
        }
    }

    public String name(UUID id) {
        synchronized (lock) {
            return names.getOrDefault(id, "?");
        }
    }

    public UUID findByName(String name) {
        synchronized (lock) {
            for (Map.Entry<UUID, String> entry : names.entrySet()) {
                if (entry.getValue() != null && entry.getValue().equalsIgnoreCase(name)) {
                    return entry.getKey();
                }
            }
        }
        return null;
    }

    public List<String> accountNames() {
        synchronized (lock) {
            return new ArrayList<>(names.values());
        }
    }

    public List<Map.Entry<UUID, Long>> top(int limit) {
        synchronized (lock) {
            return balances.entrySet().stream()
                    .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                    .limit(limit)
                    .map(e -> Map.entry(e.getKey(), e.getValue()))
                    .toList();
        }
    }

    /** Platz in der Rangliste (1 = reichster Spieler), -1 ohne Konto. */
    public int rank(UUID id) {
        synchronized (lock) {
            Long own = balances.get(id);
            if (own == null) {
                return -1;
            }
            int rank = 1;
            for (long value : balances.values()) {
                if (value > own) {
                    rank++;
                }
            }
            return rank;
        }
    }

    // ------------------------------------------------------------------ Formatierung

    public static long toCents(double amount) {
        return Math.round(amount * 100.0);
    }

    public String format(long cents) {
        String number = String.format(Locale.GERMANY, "%,.2f", cents / 100.0);
        String currency = cents == 100
                ? plugin.getConfig().getString("economy.currency-singular", "Coin")
                : plugin.getConfig().getString("economy.currency-plural", "Coins");
        return number + " " + currency;
    }

    // ------------------------------------------------------------------ Änderungen

    /** Legt ein Konto mit Startkapital an. true = neu erstellt. Aktualisiert außerdem den Namen. */
    public boolean ensureAccount(UUID id, String name) {
        synchronized (lock) {
            if (!balances.containsKey(id)) {
                long start = Math.max(0, toCents(plugin.getConfig().getDouble("economy.start-balance", 0)));
                balances.put(id, start);
                names.put(id, name);
                persist(List.of(new Snap(id, name, start)),
                        start > 0 ? new Tx(null, id, start, "START", "Startkapital") : null);
                return true;
            }
            if (name != null && !name.equals(names.get(id))) {
                names.put(id, name);
                persist(List.of(new Snap(id, name, balances.get(id))), null);
            }
            return false;
        }
    }

    public Result deposit(UUID id, long cents, String type, String note) {
        if (cents <= 0) {
            return Result.INVALID;
        }
        synchronized (lock) {
            Long current = balances.get(id);
            if (current == null) {
                return Result.NO_ACCOUNT;
            }
            long updated;
            try {
                updated = Math.addExact(current, cents);
            } catch (ArithmeticException e) {
                return Result.INVALID;
            }
            if (updated > MAX_BALANCE) {
                return Result.INVALID;
            }
            balances.put(id, updated);
            persist(List.of(new Snap(id, names.get(id), updated)), new Tx(null, id, cents, type, note));
            return Result.OK;
        }
    }

    public Result withdraw(UUID id, long cents, String type, String note) {
        if (cents <= 0) {
            return Result.INVALID;
        }
        synchronized (lock) {
            Long current = balances.get(id);
            if (current == null) {
                return Result.NO_ACCOUNT;
            }
            if (current < cents) {
                return Result.INSUFFICIENT;
            }
            long updated = current - cents;
            balances.put(id, updated);
            persist(List.of(new Snap(id, names.get(id), updated)), new Tx(id, null, cents, type, note));
            return Result.OK;
        }
    }

    public Result setBalance(UUID id, long cents, String note) {
        if (cents < 0 || cents > MAX_BALANCE) {
            return Result.INVALID;
        }
        synchronized (lock) {
            Long current = balances.get(id);
            if (current == null) {
                return Result.NO_ACCOUNT;
            }
            balances.put(id, cents);
            persist(List.of(new Snap(id, names.get(id), cents)), new Tx(null, id, cents, "SET", note));
            return Result.OK;
        }
    }

    /**
     * Überweisung. Der Sender zahlt {@code amount}, der Empfänger erhält {@code amount - fee}.
     * Beide Konten werden gemeinsam und atomar verändert.
     */
    public Result transfer(UUID from, UUID to, long amount, long fee) {
        if (amount <= 0 || fee < 0 || fee >= amount || from.equals(to)) {
            return Result.INVALID;
        }
        synchronized (lock) {
            Long fromBalance = balances.get(from);
            Long toBalance = balances.get(to);
            if (fromBalance == null || toBalance == null) {
                return Result.NO_ACCOUNT;
            }
            if (fromBalance < amount) {
                return Result.INSUFFICIENT;
            }
            long received = amount - fee;
            long newTo;
            try {
                newTo = Math.addExact(toBalance, received);
            } catch (ArithmeticException e) {
                return Result.INVALID;
            }
            if (newTo > MAX_BALANCE) {
                return Result.INVALID;
            }
            long newFrom = fromBalance - amount;
            balances.put(from, newFrom);
            balances.put(to, newTo);
            persist(List.of(new Snap(from, names.get(from), newFrom), new Snap(to, names.get(to), newTo)),
                    new Tx(from, to, received, "PAY", "Gebühr: " + fee));
            return Result.OK;
        }
    }

    // ------------------------------------------------------------------ Datenbank

    private void persist(List<Snap> snaps, Tx tx) {
        db.<Void>async(c -> {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement(
                        "REPLACE INTO accounts (uuid, name, balance) VALUES (?, ?, ?)")) {
                    for (Snap snap : snaps) {
                        ps.setString(1, snap.id().toString());
                        ps.setString(2, snap.name() == null ? "?" : snap.name());
                        ps.setLong(3, snap.balance());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                if (tx != null) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO transactions (ts, from_uuid, to_uuid, amount, type, note) VALUES (?, ?, ?, ?, ?, ?)")) {
                        ps.setLong(1, System.currentTimeMillis());
                        ps.setString(2, tx.from() == null ? null : tx.from().toString());
                        ps.setString(3, tx.to() == null ? null : tx.to().toString());
                        ps.setLong(4, tx.amount());
                        ps.setString(5, tx.type());
                        ps.setString(6, tx.note());
                        ps.executeUpdate();
                    }
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
            return null;
        }).whenComplete((r, t) -> {
            if (t != null) {
                plugin.getLogger().log(Level.SEVERE, "Konto konnte nicht gespeichert werden!", t);
            }
        });
    }

    public CompletableFuture<List<TxRow>> history(UUID id, int limit) {
        return db.async(c -> {
            List<TxRow> rows = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT ts, from_uuid, to_uuid, amount, type, note FROM transactions "
                            + "WHERE from_uuid = ? OR to_uuid = ? ORDER BY id DESC LIMIT ?")) {
                ps.setString(1, id.toString());
                ps.setString(2, id.toString());
                ps.setInt(3, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows.add(new TxRow(rs.getLong(1), uuidOrNull(rs.getString(2)), uuidOrNull(rs.getString(3)),
                                rs.getLong(4), rs.getString(5), rs.getString(6)));
                    }
                }
            }
            return rows;
        });
    }

    private static UUID uuidOrNull(String value) {
        return value == null ? null : UUID.fromString(value);
    }
}
