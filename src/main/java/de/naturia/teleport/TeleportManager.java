package de.naturia.teleport;

import de.naturia.NaturiaPlugin;
import de.naturia.db.Database;
import de.naturia.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;

/** Homes, Warps, Spawn, /back und Teleportanfragen. Wird nur vom Haupt-Thread benutzt. */
public final class TeleportManager implements Listener {

    public enum SetHomeResult { OK, LIMIT, INVALID }

    private record Pending(BukkitTask task, Location start) {}

    private record Request(UUID from, long expires) {}

    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,16}");
    /** Enthält absichtlich ein Zeichen, das in Warp-Namen verboten ist. */
    private static final String SPAWN_KEY = "#spawn";

    private final NaturiaPlugin plugin;
    private final Database db;
    private final Messages messages;

    private final Map<UUID, Map<String, Loc>> homes = new HashMap<>();
    private final Map<String, Loc> warps = new TreeMap<>();
    private Loc spawn;

    private final Map<UUID, Location> backLocations = new HashMap<>();
    private final Map<UUID, Pending> pending = new HashMap<>();
    private final Map<UUID, Request> requests = new HashMap<>();

    public TeleportManager(NaturiaPlugin plugin, Database db, Messages messages) {
        this.plugin = plugin;
        this.db = db;
        this.messages = messages;
    }

    public void load() throws SQLException {
        db.sync(c -> {
            try (Statement st = c.createStatement()) {
                try (ResultSet rs = st.executeQuery("SELECT uuid, name, world, x, y, z, yaw, pitch FROM homes")) {
                    while (rs.next()) {
                        homes.computeIfAbsent(UUID.fromString(rs.getString(1)), k -> new TreeMap<>())
                                .put(rs.getString(2), new Loc(rs.getString(3), rs.getDouble(4), rs.getDouble(5),
                                        rs.getDouble(6), rs.getFloat(7), rs.getFloat(8)));
                    }
                }
                try (ResultSet rs = st.executeQuery("SELECT name, world, x, y, z, yaw, pitch FROM warps")) {
                    while (rs.next()) {
                        Loc loc = new Loc(rs.getString(2), rs.getDouble(3), rs.getDouble(4), rs.getDouble(5),
                                rs.getFloat(6), rs.getFloat(7));
                        if (SPAWN_KEY.equals(rs.getString(1))) {
                            spawn = loc;
                        } else {
                            warps.put(rs.getString(1), loc);
                        }
                    }
                }
            }
            return null;
        });
        plugin.getLogger().info(homes.values().stream().mapToInt(Map::size).sum() + " Homes und "
                + warps.size() + " Warps geladen.");
    }

    // ------------------------------------------------------------------ Namen

    /** Kleingeschrieben und geprüft, sonst null. */
    public static String validName(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.toLowerCase(java.util.Locale.ROOT);
        return NAME.matcher(name).matches() ? name : null;
    }

    // ------------------------------------------------------------------ Homes

    public Map<String, Loc> homes(UUID id) {
        return Collections.unmodifiableMap(homes.getOrDefault(id, Map.of()));
    }

    public int homeLimit(Player player) {
        int limit = plugin.getConfig().getInt("homes.default-limit", 3);
        for (int i = 100; i > limit; i--) {
            if (player.hasPermission("naturia.homes." + i)) {
                return i;
            }
        }
        return limit;
    }

    public SetHomeResult setHome(Player player, String rawName) {
        String name = validName(rawName);
        if (name == null) {
            return SetHomeResult.INVALID;
        }
        Map<String, Loc> own = homes.computeIfAbsent(player.getUniqueId(), k -> new TreeMap<>());
        if (!own.containsKey(name) && own.size() >= homeLimit(player)) {
            return SetHomeResult.LIMIT;
        }
        Loc loc = Loc.of(player.getLocation());
        own.put(name, loc);
        db.update("REPLACE INTO homes (uuid, name, world, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                player.getUniqueId().toString(), name, loc.world(), loc.x(), loc.y(), loc.z(), loc.yaw(), loc.pitch());
        return SetHomeResult.OK;
    }

    public boolean deleteHome(UUID id, String rawName) {
        String name = validName(rawName);
        Map<String, Loc> own = homes.get(id);
        if (name == null || own == null || own.remove(name) == null) {
            return false;
        }
        db.update("DELETE FROM homes WHERE uuid = ? AND name = ?", id.toString(), name);
        return true;
    }

    // ------------------------------------------------------------------ Warps & Spawn

    public Collection<String> warpNames() {
        return Collections.unmodifiableCollection(warps.keySet());
    }

    public Loc warp(String rawName) {
        String name = validName(rawName);
        return name == null ? null : warps.get(name);
    }

    public boolean setWarp(String rawName, Location location) {
        String name = validName(rawName);
        if (name == null) {
            return false;
        }
        Loc loc = Loc.of(location);
        warps.put(name, loc);
        saveWarp(name, loc);
        return true;
    }

    public boolean deleteWarp(String rawName) {
        String name = validName(rawName);
        if (name == null || warps.remove(name) == null) {
            return false;
        }
        db.update("DELETE FROM warps WHERE name = ?", name);
        return true;
    }

    public Location spawn() {
        if (spawn != null) {
            Location location = spawn.toLocation();
            if (location != null) {
                return location;
            }
        }
        return Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    public void setSpawn(Location location) {
        spawn = Loc.of(location);
        saveWarp(SPAWN_KEY, spawn);
    }

    private void saveWarp(String name, Loc loc) {
        db.update("REPLACE INTO warps (name, world, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?)",
                name, loc.world(), loc.x(), loc.y(), loc.z(), loc.yaw(), loc.pitch());
    }

    // ------------------------------------------------------------------ /back

    public Location back(UUID id) {
        Location location = backLocations.get(id);
        return location == null ? null : location.clone();
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if (cause == PlayerTeleportEvent.TeleportCause.COMMAND || cause == PlayerTeleportEvent.TeleportCause.PLUGIN) {
            backLocations.put(event.getPlayer().getUniqueId(), event.getFrom().clone());
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (player.hasPermission("naturia.back.death")) {
            backLocations.put(player.getUniqueId(), player.getLocation().clone());
        }
    }

    // ------------------------------------------------------------------ Teleport mit Wartezeit

    public void teleport(Player player, Location destination, String targetName) {
        if (destination == null || destination.getWorld() == null) {
            messages.send(player, "teleport.world-missing");
            return;
        }
        cancelPending(player.getUniqueId(), false);
        int warmup = plugin.getConfig().getInt("teleport.warmup-seconds", 3);
        if (warmup <= 0 || player.hasPermission("naturia.teleport.bypass")) {
            perform(player, destination, targetName);
            return;
        }
        messages.send(player, "teleport.warmup", "seconds", warmup, "target", targetName);
        Location start = player.getLocation();
        UUID id = player.getUniqueId();
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            pending.remove(id);
            if (player.isOnline()) {
                perform(player, destination, targetName);
            }
        }, warmup * 20L);
        pending.put(id, new Pending(task, start));
    }

    private void perform(Player player, Location destination, String targetName) {
        player.teleportAsync(destination).thenAccept(success -> {
            if (success) {
                messages.send(player, "teleport.done", "target", targetName);
            } else {
                messages.send(player, "teleport.failed");
            }
        });
    }

    private void cancelPending(UUID id, boolean notify) {
        Pending entry = pending.remove(id);
        if (entry == null) {
            return;
        }
        entry.task().cancel();
        if (notify) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                messages.send(player, "teleport.cancelled");
            }
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Pending entry = pending.get(event.getPlayer().getUniqueId());
        if (entry == null || !plugin.getConfig().getBoolean("teleport.cancel-on-move", true)) {
            return;
        }
        Location to = event.getTo();
        Location start = entry.start();
        if (to.getWorld() != start.getWorld() || to.getBlockX() != start.getBlockX()
                || to.getBlockY() != start.getBlockY() || to.getBlockZ() != start.getBlockZ()) {
            cancelPending(event.getPlayer().getUniqueId(), true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        cancelPending(id, false);
        requests.remove(id);
        backLocations.remove(id);
    }

    // ------------------------------------------------------------------ Teleportanfragen (/tpa)

    public void sendRequest(Player from, Player to) {
        if (from.equals(to)) {
            messages.send(from, "tpa.self");
            return;
        }
        long timeout = plugin.getConfig().getLong("teleport.tpa-timeout-seconds", 60);
        requests.put(to.getUniqueId(), new Request(from.getUniqueId(), System.currentTimeMillis() + timeout * 1000L));
        messages.send(from, "tpa.sent", "player", to.getName());
        messages.send(to, "tpa.received", "player", from.getName(), "seconds", timeout);
    }

    public void acceptRequest(Player target) {
        Request request = requests.remove(target.getUniqueId());
        if (request == null || request.expires() < System.currentTimeMillis()) {
            messages.send(target, "tpa.none");
            return;
        }
        Player from = Bukkit.getPlayer(request.from());
        if (from == null) {
            messages.send(target, "tpa.offline");
            return;
        }
        messages.send(target, "tpa.accepted", "player", from.getName());
        messages.send(from, "tpa.accepted-notify", "player", target.getName());
        teleport(from, target.getLocation(), target.getName());
    }

    public void denyRequest(Player target) {
        Request request = requests.remove(target.getUniqueId());
        if (request == null || request.expires() < System.currentTimeMillis()) {
            messages.send(target, "tpa.none");
            return;
        }
        Player from = Bukkit.getPlayer(request.from());
        messages.send(target, "tpa.denied", "player", from == null ? "?" : from.getName());
        if (from != null) {
            messages.send(from, "tpa.denied-notify", "player", target.getName());
        }
    }
}
