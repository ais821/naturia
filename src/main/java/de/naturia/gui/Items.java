package de.naturia.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Arrays;
import java.util.List;

/** Kleine Hilfen zum Bauen von Menü-Items (MiniMessage, ohne kursiven Standard-Stil). */
public final class Items {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private Items() {}

    public static Component text(String miniMessage) {
        return MM.deserialize(miniMessage).decoration(TextDecoration.ITALIC, false);
    }

    public static ItemStack of(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(text(name));
            if (lore.length > 0) {
                meta.lore(Arrays.stream(lore).map(Items::text).toList());
            }
        });
        return item;
    }

    public static ItemStack of(Material material, String name, List<String> lore) {
        return of(material, name, lore.toArray(new String[0]));
    }

    public static ItemStack head(OfflinePlayer owner, String name, String... lore) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        item.editMeta(SkullMeta.class, meta -> {
            meta.setOwningPlayer(owner);
            meta.displayName(text(name));
            if (lore.length > 0) {
                meta.lore(Arrays.stream(lore).map(Items::text).toList());
            }
        });
        return item;
    }

    public static ItemStack filler() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        item.editMeta(meta -> meta.displayName(Component.empty()));
        return item;
    }
}
