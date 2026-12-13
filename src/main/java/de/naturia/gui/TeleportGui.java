package de.naturia.gui;

import de.naturia.NaturiaPlugin;
import de.naturia.teleport.Loc;
import de.naturia.teleport.TeleportManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Map;

/** Teleportationsmenü: Spawn, Homes (Links = hin, Rechts = löschen), Warps, Zurück. */
public final class TeleportGui extends Gui {

    private static final int MAX_HOMES = 18;   // Slots 9-26
    private static final int MAX_WARPS = 9;    // Slots 36-44

    public TeleportGui(NaturiaPlugin plugin) {
        super(plugin);
    }

    @Override
    protected Component title() {
        return Items.text("<dark_green><bold>Naturia <gray>» Teleportation");
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void build(Player viewer) {
        TeleportManager tm = plugin.teleports();

        set(4, Items.of(Material.COMPASS, "<green><bold>Spawn", "<gray>Klicke zum Teleportieren."), e -> {
            viewer.closeInventory();
            tm.teleport(viewer, tm.spawn(), "Spawn");
        });

        int slot = 9;
        for (Map.Entry<String, Loc> home : tm.homes(viewer.getUniqueId()).entrySet()) {
            if (slot >= 9 + MAX_HOMES) {
                break;
            }
            String name = home.getKey();
            Loc loc = home.getValue();
            set(slot++, Items.of(Material.RED_BED, "<red><bold>Home <white>" + name,
                            "<gray>Welt: <white>" + loc.world(),
                            "<gray>Position: <white>" + Math.round(loc.x()) + ", " + Math.round(loc.y()) + ", " + Math.round(loc.z()),
                            "",
                            "<green>Linksklick: <gray>teleportieren",
                            "<red>Rechtsklick: <gray>löschen"),
                    e -> {
                        if (e.isRightClick()) {
                            openNext(viewer, new ConfirmGui(plugin, "<red>Home <white>" + name + "<red> löschen?",
                                    () -> tm.deleteHome(viewer.getUniqueId(), name),
                                    () -> new TeleportGui(plugin)));
                        } else {
                            Location target = loc.toLocation();
                            viewer.closeInventory();
                            tm.teleport(viewer, target, "Home " + name);
                        }
                    });
        }

        int warpSlot = 36;
        for (String warpName : tm.warpNames()) {
            if (warpSlot >= 36 + MAX_WARPS) {
                break;
            }
            Loc loc = tm.warp(warpName);
            set(warpSlot++, Items.of(Material.ENDER_PEARL, "<light_purple><bold>Warp <white>" + warpName,
                    "<gray>Klicke zum Teleportieren."), e -> {
                viewer.closeInventory();
                tm.teleport(viewer, loc == null ? null : loc.toLocation(), "Warp " + warpName);
            });
        }

        set(45, Items.of(Material.CLOCK, "<yellow>Zurück zum letzten Ort", "<gray>Wie <white>/back"), e -> {
            Location back = tm.back(viewer.getUniqueId());
            viewer.closeInventory();
            if (back == null) {
                plugin.messages().send(viewer, "teleport.no-back");
            } else {
                tm.teleport(viewer, back, "deinem letzten Ort");
            }
        });
        set(49, Items.of(Material.ARROW, "<gray>Zurück"), e -> openNext(viewer, new MainMenu(plugin)));
    }
}
