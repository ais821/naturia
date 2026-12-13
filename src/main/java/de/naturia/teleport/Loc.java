package de.naturia.teleport;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/** Speicherbare Position (Weltname statt Welt-Objekt). */
public record Loc(String world, double x, double y, double z, float yaw, float pitch) {

    public static Loc of(Location location) {
        return new Loc(location.getWorld().getName(), location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch());
    }

    /** null, wenn die Welt nicht geladen ist. */
    public Location toLocation() {
        World w = Bukkit.getWorld(world);
        return w == null ? null : new Location(w, x, y, z, yaw, pitch);
    }
}
