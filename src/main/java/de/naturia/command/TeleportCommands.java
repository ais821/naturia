package de.naturia.command;

import de.naturia.NaturiaPlugin;
import de.naturia.teleport.Loc;
import de.naturia.teleport.TeleportManager;
import de.naturia.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /spawn /setspawn /sethome /home /homes /delhome /warp /setwarp /delwarp /back /tpa /tpaccept /tpdeny */
public final class TeleportCommands implements TabExecutor {

    private final TeleportManager tm;
    private final Messages msg;

    public TeleportCommands(NaturiaPlugin plugin) {
        this.tm = plugin.teleports();
        this.msg = plugin.messages();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            msg.send(sender, "general.players-only");
            return true;
        }
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "spawn" -> tm.teleport(p, tm.spawn(), "Spawn");
            case "setspawn" -> {
                tm.setSpawn(p.getLocation());
                msg.send(p, "spawn.set");
            }
            case "sethome" -> setHome(p, args);
            case "home" -> home(p, args);
            case "homes" -> listHomes(p);
            case "delhome" -> delHome(p, args);
            case "warp" -> warp(p, args);
            case "setwarp" -> setWarp(p, args);
            case "delwarp" -> delWarp(p, args);
            case "back" -> back(p);
            case "tpa" -> tpa(p, args);
            case "tpaccept" -> tm.acceptRequest(p);
            case "tpdeny" -> tm.denyRequest(p);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void setHome(Player p, String[] args) {
        String name = args.length > 0 ? args[0] : "home";
        switch (tm.setHome(p, name)) {
            case OK -> msg.send(p, "home.set", "name", name.toLowerCase(Locale.ROOT));
            case LIMIT -> msg.send(p, "home.limit", "limit", tm.homeLimit(p));
            case INVALID -> msg.send(p, "home.invalid-name");
        }
    }

    private void home(Player p, String[] args) {
        Map<String, Loc> homes = tm.homes(p.getUniqueId());
        String name;
        if (args.length > 0) {
            name = args[0].toLowerCase(Locale.ROOT);
        } else if (homes.containsKey("home")) {
            name = "home";
        } else if (homes.size() == 1) {
            name = homes.keySet().iterator().next();
        } else {
            listHomes(p);
            return;
        }
        Loc loc = homes.get(name);
        if (loc == null) {
            msg.send(p, "home.unknown", "name", name);
            return;
        }
        tm.teleport(p, loc.toLocation(), "Home " + name);
    }

    private void listHomes(Player p) {
        Map<String, Loc> homes = tm.homes(p.getUniqueId());
        if (homes.isEmpty()) {
            msg.send(p, "home.list-empty");
            return;
        }
        msg.send(p, "home.list", "count", homes.size(), "limit", tm.homeLimit(p),
                "homes", String.join(", ", homes.keySet()));
    }

    private void delHome(Player p, String[] args) {
        if (args.length != 1) {
            msg.send(p, "general.usage", "usage", "/delhome <Name>");
            return;
        }
        String name = args[0].toLowerCase(Locale.ROOT);
        if (tm.deleteHome(p.getUniqueId(), name)) {
            msg.send(p, "home.deleted", "name", name);
        } else {
            msg.send(p, "home.unknown", "name", name);
        }
    }

    private void warp(Player p, String[] args) {
        if (args.length == 0) {
            Collection<String> names = tm.warpNames();
            if (names.isEmpty()) {
                msg.send(p, "warp.list-empty");
            } else {
                msg.send(p, "warp.list", "warps", String.join(", ", names));
            }
            return;
        }
        Loc loc = tm.warp(args[0]);
        if (loc == null) {
            msg.send(p, "warp.unknown", "name", args[0]);
            return;
        }
        tm.teleport(p, loc.toLocation(), "Warp " + args[0].toLowerCase(Locale.ROOT));
    }

    private void setWarp(Player p, String[] args) {
        if (args.length != 1) {
            msg.send(p, "general.usage", "usage", "/setwarp <Name>");
            return;
        }
        if (tm.setWarp(args[0], p.getLocation())) {
            msg.send(p, "warp.set", "name", args[0].toLowerCase(Locale.ROOT));
        } else {
            msg.send(p, "warp.invalid-name");
        }
    }

    private void delWarp(Player p, String[] args) {
        if (args.length != 1) {
            msg.send(p, "general.usage", "usage", "/delwarp <Name>");
            return;
        }
        if (tm.deleteWarp(args[0])) {
            msg.send(p, "warp.deleted", "name", args[0].toLowerCase(Locale.ROOT));
        } else {
            msg.send(p, "warp.unknown", "name", args[0]);
        }
    }

    private void back(Player p) {
        Location location = tm.back(p.getUniqueId());
        if (location == null) {
            msg.send(p, "teleport.no-back");
            return;
        }
        tm.teleport(p, location, "deinem letzten Ort");
    }

    private void tpa(Player p, String[] args) {
        if (args.length != 1) {
            msg.send(p, "general.usage", "usage", "/tpa <Spieler>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            msg.send(p, "general.player-not-found", "player", args[0]);
            return;
        }
        tm.sendRequest(p, target);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p) || args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        Collection<String> options = switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "home", "delhome" -> tm.homes(p.getUniqueId()).keySet();
            case "warp", "delwarp" -> tm.warpNames();
            case "tpa" -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
            default -> List.<String>of();
        };
        return options.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
