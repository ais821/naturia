package de.naturia.gui;

import de.naturia.NaturiaPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.function.Supplier;

/** Bestätigungsmenü für wichtige Aktionen. */
public final class ConfirmGui extends Gui {

    private final String question;
    private final Runnable onConfirm;
    private final Supplier<Gui> backTo;

    public ConfirmGui(NaturiaPlugin plugin, String question, Runnable onConfirm, Supplier<Gui> backTo) {
        super(plugin);
        this.question = question;
        this.onConfirm = onConfirm;
        this.backTo = backTo;
    }

    @Override
    protected Component title() {
        return Items.text("<dark_red><bold>Bestätigen");
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void build(Player viewer) {
        set(13, Items.of(Material.PAPER, question));
        set(11, Items.of(Material.LIME_CONCRETE, "<green><bold>Ja, bestätigen"), e -> {
            onConfirm.run();
            openNext(viewer, backTo.get());
        });
        set(15, Items.of(Material.RED_CONCRETE, "<red><bold>Abbrechen"), e -> openNext(viewer, backTo.get()));
    }
}
