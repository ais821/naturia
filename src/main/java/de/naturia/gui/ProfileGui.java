package de.naturia.gui;

import de.naturia.NaturiaPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Spielerprofil mit den bisher vorhandenen Daten. */
public final class ProfileGui extends Gui {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.systemDefault());

    public ProfileGui(NaturiaPlugin plugin) {
        super(plugin);
    }

    @Override
    protected Component title() {
        return Items.text("<dark_green><bold>Naturia <gray>» Profil");
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void build(Player viewer) {
        var eco = plugin.economy();
        var id = viewer.getUniqueId();

        long minutes = viewer.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20L / 60L;
        int rank = eco.rank(id);
        int homes = plugin.teleports().homes(id).size();

        set(4, Items.head(viewer, "<green><bold>" + viewer.getName()));
        set(10, Items.of(Material.GOLD_INGOT, "<gold>Kontostand",
                "<white>" + eco.format(eco.balance(id)),
                "<gray>Platz in der Rangliste: <white>" + (rank > 0 ? "#" + rank : "-")));
        set(12, Items.of(Material.CLOCK, "<yellow>Spielzeit", "<white>" + (minutes / 60) + " Std. " + (minutes % 60) + " Min."));
        set(14, Items.of(Material.RED_BED, "<red>Homes", "<white>" + homes + " <gray>/ <white>" + plugin.teleports().homeLimit(viewer)));
        set(16, Items.of(Material.WRITABLE_BOOK, "<aqua>Beigetreten",
                "<white>" + DATE.format(Instant.ofEpochMilli(viewer.getFirstPlayed()))));
        set(22, Items.of(Material.ARROW, "<gray>Zurück"), e -> openNext(viewer, new MainMenu(plugin)));
    }
}
