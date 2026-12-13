package de.naturia.db;

import de.naturia.NaturiaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Datenbankzugriff (SQLite oder MySQL). Alle Zugriffe laufen über EINEN Thread,
 * dadurch sind Schreibvorgänge streng nacheinander geordnet.
 */
public final class Database {

    @FunctionalInterface
    public interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    private final NaturiaPlugin plugin;
    private final boolean mysql;
    private final String url;
    private final String user;
    private final String password;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> new Thread(r, "Naturia-DB"));
    private Connection connection;

    public Database(NaturiaPlugin plugin) throws SQLException {
        this.plugin = plugin;
        var cfg = plugin.getConfig();
        this.mysql = cfg.getString("database.type", "sqlite").toLowerCase(Locale.ROOT).equals("mysql");
        if (mysql) {
            this.url = "jdbc:mysql://" + cfg.getString("database.mysql.host", "localhost")
                    + ":" + cfg.getInt("database.mysql.port", 3306)
                    + "/" + cfg.getString("database.mysql.database", "naturia")
                    + "?useUnicode=true&characterEncoding=utf8&autoReconnect=true";
            this.user = cfg.getString("database.mysql.user", "root");
            this.password = cfg.getString("database.mysql.password", "");
        } else {
            plugin.getDataFolder().mkdirs();
            File file = new File(plugin.getDataFolder(), cfg.getString("database.sqlite-file", "naturia.db"));
            this.url = "jdbc:sqlite:" + file.getAbsolutePath();
            this.user = null;
            this.password = null;
        }
        connection(); // Verbindung testen
    }

    private synchronized Connection connection() throws SQLException {
        if (connection == null || connection.isClosed() || !connection.isValid(2)) {
            connection = DriverManager.getConnection(url, user, password);
            if (!mysql) {
                try (Statement st = connection.createStatement()) {
                    st.execute("PRAGMA journal_mode=WAL");
                }
            }
        }
        return connection;
    }

    public <T> CompletableFuture<T> async(Work<T> work) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return work.run(connection());
            } catch (SQLException e) {
                throw new CompletionException(e);
            }
        }, executor);
    }

    /** Blockiert bis fertig. NUR beim Start benutzen, niemals im Datenbank-Thread. */
    public <T> T sync(Work<T> work) throws SQLException {
        try {
            return async(work).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof SQLException sql) {
                throw sql;
            }
            throw new SQLException(e.getCause());
        }
    }

    /** Einzelnes INSERT/UPDATE/DELETE im Hintergrund; Fehler werden geloggt. */
    public CompletableFuture<Void> update(String sql, Object... params) {
        return this.<Void>async(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < params.length; i++) {
                    ps.setObject(i + 1, params[i]);
                }
                ps.executeUpdate();
            }
            return null;
        }).whenComplete((r, t) -> {
            if (t != null) {
                plugin.getLogger().log(Level.SEVERE, "Datenbankfehler bei: " + sql, t);
            }
        });
    }

    public boolean isMysql() {
        return mysql;
    }

    public void createSchema() throws SQLException {
        String id = mysql ? "BIGINT AUTO_INCREMENT PRIMARY KEY" : "INTEGER PRIMARY KEY AUTOINCREMENT";
        sync(c -> {
            try (Statement st = c.createStatement()) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS accounts ("
                        + "uuid VARCHAR(36) PRIMARY KEY, name VARCHAR(32) NOT NULL, balance BIGINT NOT NULL)");
                st.executeUpdate("CREATE TABLE IF NOT EXISTS transactions ("
                        + "id " + id + ", ts BIGINT NOT NULL, from_uuid VARCHAR(36), to_uuid VARCHAR(36), "
                        + "amount BIGINT NOT NULL, type VARCHAR(32) NOT NULL, note VARCHAR(255))");
                st.executeUpdate("CREATE TABLE IF NOT EXISTS homes ("
                        + "uuid VARCHAR(36) NOT NULL, name VARCHAR(32) NOT NULL, world VARCHAR(64) NOT NULL, "
                        + "x DOUBLE NOT NULL, y DOUBLE NOT NULL, z DOUBLE NOT NULL, yaw FLOAT NOT NULL, pitch FLOAT NOT NULL, "
                        + "PRIMARY KEY (uuid, name))");
                st.executeUpdate("CREATE TABLE IF NOT EXISTS warps ("
                        + "name VARCHAR(32) PRIMARY KEY, world VARCHAR(64) NOT NULL, "
                        + "x DOUBLE NOT NULL, y DOUBLE NOT NULL, z DOUBLE NOT NULL, yaw FLOAT NOT NULL, pitch FLOAT NOT NULL)");
            }
            return null;
        });
    }

    /** Wartet auf alle offenen Schreibvorgänge und schließt die Verbindung. */
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("Datenbank-Warteschlange wurde nicht rechtzeitig geleert!");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException ignored) {
            // nichts mehr zu tun
        }
    }
}
