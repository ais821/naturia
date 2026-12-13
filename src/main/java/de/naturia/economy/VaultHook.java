package de.naturia.economy;

import de.naturia.NaturiaPlugin;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.plugin.ServicePriority;

/** Eigene Klasse, damit Vault-Klassen nur geladen werden, wenn Vault wirklich installiert ist. */
public final class VaultHook {
    private VaultHook() {}

    public static void register(NaturiaPlugin plugin, EconomyManager economy) {
        plugin.getServer().getServicesManager()
                .register(Economy.class, new VaultEconomy(economy), plugin, ServicePriority.Highest);
        plugin.getLogger().info("Vault-Economy-Schnittstelle registriert.");
    }
}
