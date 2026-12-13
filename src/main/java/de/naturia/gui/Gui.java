package de.naturia.gui;

import de.naturia.NaturiaPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Basisklasse für alle Naturia-Menüs. Alle Klicks in diesen Inventaren werden abgebrochen. */
public abstract class Gui implements InventoryHolder {

    protected final NaturiaPlugin plugin;
    private Inventory inventory;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();

    protected Gui(NaturiaPlugin plugin) {
        this.plugin = plugin;
    }

    protected abstract Component title();

    protected abstract int rows();

    /** Füllt das Menü über {@link #set}. Leere Slots bleiben Platzhalter-Glas. */
    protected abstract void build(Player viewer);

    public final void open(Player viewer) {
        inventory = Bukkit.createInventory(this, rows() * 9, title());
        fill(viewer);
        viewer.openInventory(inventory);
    }

    private void fill(Player viewer) {
        actions.clear();
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, Items.filler());
        }
        build(viewer);
    }

    protected final void set(int slot, ItemStack item, Consumer<InventoryClickEvent> onClick) {
        inventory.setItem(slot, item);
        if (onClick != null) {
            actions.put(slot, onClick);
        } else {
            actions.remove(slot);
        }
    }

    protected final void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    /** Öffnet ein anderes Menü im nächsten Tick (sicher innerhalb eines Klick-Events). */
    protected final void openNext(Player viewer, Gui next) {
        Bukkit.getScheduler().runTask(plugin, () -> next.open(viewer));
    }

    final void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getClickedInventory() != inventory) {
            return;
        }
        Consumer<InventoryClickEvent> action = actions.get(event.getSlot());
        if (action != null) {
            action.accept(event);
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
