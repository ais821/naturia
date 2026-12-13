package de.naturia;

import de.naturia.command.EconomyCommands;
import de.naturia.command.TeleportCommands;
import de.naturia.db.Database;
import de.naturia.economy.EconomyManager;
import de.naturia.economy.VaultHook;
import de.naturia.gui.GuiManager;
import de.naturia.gui.MainMenu;
import de.naturia.teleport.TeleportManager;
import de.naturia.util.Messages;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.logging.Level;

public final class NaturiaPlugin extends JavaPlugin implements Listener {

    private Messages messages;
    private Database database;
    private EconomyManager economy;
    private TeleportManager teleports;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        messages = new Messages(this);

        try {
            database = new Database(this);
            database.createSchema();
            economy = new EconomyManager(this, database);
            economy.load();
            teleports = new TeleportManager(this, database, messages);
            teleports.load();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Naturia konnte nicht starten (Datenbank?):", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(teleports, this);
        getServer().getPluginManager().registerEvents(new GuiManager(), this);

        EconomyCommands economyCommands = new EconomyCommands(this);
        for (String name : List.of("balance", "pay", "baltop", "transactions", "eco")) {
            bind(name, economyCommands);
        }
        TeleportCommands teleportCommands = new TeleportCommands(this);
        for (String name : List.of("spawn", "setspawn", "sethome", "home", "homes", "delhome",
                "warp", "setwarp", "delwarp", "back", "tpa", "tpaccept", "tpdeny")) {
            bind(name, teleportCommands);
        }

        PluginCommand menu = getCommand("menu");
        if (menu != null) {
            menu.setExecutor((sender, command, label, args) -> {
                if (sender instanceof Player player) {
                    new MainMenu(this).open(player);
                } else {
                    messages.send(sender, "general.players-only");
                }
                return true;
            });
        }
        PluginCommand naturia = getCommand("naturia");
        if (naturia != null) {
            naturia.setExecutor((sender, command, label, args) -> {
                if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                    reloadConfig();
                    messages.reload();
                    messages.send(sender, "general.reloaded");
                } else {
                    messages.send(sender, "general.usage", "usage", "/naturia reload");
                }
                return true;
            });
        }

        if (getServer().getPluginManager().getPlugin("Vault") != null) {
            VaultHook.register(this, economy);
        } else {
            getLogger().info("Vault nicht gefunden - Economy läuft ohne Vault-Schnittstelle.");
        }
        getLogger().info("Naturia " + getPluginMeta().getVersion() + " gestartet.");
    }

    @Override
    public void onDisable() {
        if (database != null) {
            database.shutdown();
        }
    }

    private void bind(String name, TabExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Befehl nicht in plugin.yml: " + name);
            return;
        }
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        economy.ensureAccount(event.getPlayer().getUniqueId(), event.getPlayer().getName());
    }

    public Messages messages() {
        return messages;
    }

    public Database database() {
        return database;
    }

    public EconomyManager economy() {
        return economy;
    }

    public TeleportManager teleports() {
        return teleports;
    }
}
