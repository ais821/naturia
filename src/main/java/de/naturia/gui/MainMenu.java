package de.naturia.gui;

import de.naturia.NaturiaPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Hauptmenü (/menu). Enthält nur Bereiche, die bereits vollständig umgesetzt sind. */
public final class MainMenu extends Gui {

    public MainMenu(NaturiaPlugin plugin) {
        super(plugin);
    }

    @Override
    protected Component title() {
        return Items.text("<dark_green><bold>Naturia <gray>» Menü");
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void build(Player viewer) {
        set(10, Items.head(viewer, "<green><bold>Spielerprofil", "<gray>Deine Statistiken und dein Kontostand."),
                e -> openNext(viewer, new ProfileGui(plugin)));
        set(12, Items.of(Material.GOLD_INGOT, "<gold><bold>Wirtschaft",
                        "<gray>Kontostand, Rangliste und Überweisungen."),
                e -> openNext(viewer, new EconomyGui(plugin)));
        set(14, Items.of(Material.ENDER_PEARL, "<light_purple><bold>Teleportation",
                        "<gray>Spawn, Homes und Warps."),
                e -> openNext(viewer, new TeleportGui(plugin)));
        set(16, Items.of(Material.BOOK, "<aqua><bold>Hilfe", "<gray>Alle Befehle im Überblick."),
                e -> openNext(viewer, new HelpGui(plugin)));
        set(22, Items.of(Material.BARRIER, "<red>Schließen"), e -> viewer.closeInventory());
    }
}
