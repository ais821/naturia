package de.naturia.gui;

import de.naturia.NaturiaPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Wirtschaftsübersicht. */
public final class EconomyGui extends Gui {

    public EconomyGui(NaturiaPlugin plugin) {
        super(plugin);
    }

    @Override
    protected Component title() {
        return Items.text("<dark_green><bold>Naturia <gray>» Wirtschaft");
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void build(Player viewer) {
        var eco = plugin.economy();
        var id = viewer.getUniqueId();

        set(11, Items.of(Material.GOLD_INGOT, "<gold><bold>Dein Kontostand", "<white>" + eco.format(eco.balance(id))));

        List<String> top = new ArrayList<>();
        int rank = 1;
        for (Map.Entry<UUID, Long> entry : eco.top(10)) {
            top.add("<yellow>" + rank++ + ". <white>" + eco.name(entry.getKey()) + " <dark_gray>- <gold>" + eco.format(entry.getValue()));
        }
        if (top.isEmpty()) {
            top.add("<gray>Noch keine Konten.");
        }
        set(13, Items.of(Material.NETHER_STAR, "<yellow><bold>Reichste Spieler", top));

        double fee = plugin.getConfig().getDouble("economy.pay-fee-percent", 0);
        set(15, Items.of(Material.PAPER, "<aqua><bold>Geld senden",
                "<gray>Befehl: <white>/pay [Spieler] [Betrag]",
                "<gray>Gebühr: <white>" + fee + " %",
                "<gray>Verlauf: <white>/transactions"));
        set(22, Items.of(Material.ARROW, "<gray>Zurück"), e -> openNext(viewer, new MainMenu(plugin)));
    }
}
