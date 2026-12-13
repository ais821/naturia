package de.naturia.gui;

import de.naturia.NaturiaPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Befehlsübersicht. */
public final class HelpGui extends Gui {

    public HelpGui(NaturiaPlugin plugin) {
        super(plugin);
    }

    @Override
    protected Component title() {
        return Items.text("<dark_green><bold>Naturia <gray>» Hilfe");
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void build(Player viewer) {
        set(10, Items.of(Material.GOLD_INGOT, "<gold><bold>Wirtschaft",
                "<white>/balance <gray>- Kontostand",
                "<white>/pay [Spieler] [Betrag] <gray>- Geld senden",
                "<white>/baltop <gray>- Rangliste",
                "<white>/transactions <gray>- Verlauf"));
        set(12, Items.of(Material.RED_BED, "<red><bold>Homes",
                "<white>/sethome [Name] <gray>- Home setzen",
                "<white>/home [Name] <gray>- Teleportieren",
                "<white>/homes <gray>- Liste",
                "<white>/delhome [Name] <gray>- Löschen"));
        set(14, Items.of(Material.ENDER_PEARL, "<light_purple><bold>Teleportation",
                "<white>/spawn <gray>- Zum Spawn",
                "<white>/warp [Name] <gray>- Warps",
                "<white>/back <gray>- Letzter Ort"));
        set(16, Items.of(Material.PLAYER_HEAD, "<green><bold>Spieler",
                "<white>/tpa [Spieler] <gray>- Anfrage senden",
                "<white>/tpaccept <gray>- Annehmen",
                "<white>/tpdeny <gray>- Ablehnen",
                "<white>/menu <gray>- Dieses Menü"));
        set(22, Items.of(Material.ARROW, "<gray>Zurück"), e -> openNext(viewer, new MainMenu(plugin)));
    }
}
