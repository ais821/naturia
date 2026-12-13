package de.naturia.economy;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.List;
import java.util.UUID;

/** Vault-Schnittstelle zur Naturia-Wirtschaft (keine Bank-Unterstützung, keine Welt-Konten). */
@SuppressWarnings("deprecation")
public final class VaultEconomy implements Economy {

    private final EconomyManager eco;

    public VaultEconomy(EconomyManager eco) {
        this.eco = eco;
    }

    // ---- Hilfen

    private static OfflinePlayer byName(String name) {
        return Bukkit.getOfflinePlayer(name);
    }

    private EconomyResponse success(double amount, UUID id) {
        return new EconomyResponse(amount, eco.balance(id) / 100.0, ResponseType.SUCCESS, null);
    }

    private EconomyResponse failure(UUID id, String message) {
        return new EconomyResponse(0, eco.balance(id) / 100.0, ResponseType.FAILURE, message);
    }

    private EconomyResponse bankUnsupported() {
        return new EconomyResponse(0, 0, ResponseType.NOT_IMPLEMENTED, "Banken werden nicht unterstützt.");
    }

    private EconomyResponse withdraw(OfflinePlayer player, double amount) {
        UUID id = player.getUniqueId();
        if (amount < 0 || !Double.isFinite(amount)) {
            return failure(id, "Ungültiger Betrag.");
        }
        long cents = EconomyManager.toCents(amount);
        if (cents == 0) {
            return success(0, id);
        }
        return switch (eco.withdraw(id, cents, "VAULT", "Vault")) {
            case OK -> success(amount, id);
            case INSUFFICIENT -> failure(id, "Nicht genug Guthaben.");
            case NO_ACCOUNT -> failure(id, "Kein Konto vorhanden.");
            case INVALID -> failure(id, "Ungültiger Betrag.");
        };
    }

    private EconomyResponse deposit(OfflinePlayer player, double amount) {
        UUID id = player.getUniqueId();
        if (amount < 0 || !Double.isFinite(amount)) {
            return failure(id, "Ungültiger Betrag.");
        }
        eco.ensureAccount(id, player.getName());
        long cents = EconomyManager.toCents(amount);
        if (cents == 0) {
            return success(0, id);
        }
        return switch (eco.deposit(id, cents, "VAULT", "Vault")) {
            case OK -> success(amount, id);
            case NO_ACCOUNT -> failure(id, "Kein Konto vorhanden.");
            case INSUFFICIENT, INVALID -> failure(id, "Betrag ungültig oder zu hoch.");
        };
    }

    // ---- Allgemein

    @Override public boolean isEnabled() { return true; }
    @Override public String getName() { return "Naturia"; }
    @Override public boolean hasBankSupport() { return false; }
    @Override public int fractionalDigits() { return 2; }
    @Override public String format(double amount) { return eco.format(EconomyManager.toCents(amount)); }
    @Override public String currencyNamePlural() { return "Coins"; }
    @Override public String currencyNameSingular() { return "Coin"; }

    // ---- Konten

    @Override public boolean hasAccount(String name) { return hasAccount(byName(name)); }
    @Override public boolean hasAccount(OfflinePlayer player) { return eco.hasAccount(player.getUniqueId()); }
    @Override public boolean hasAccount(String name, String world) { return hasAccount(name); }
    @Override public boolean hasAccount(OfflinePlayer player, String world) { return hasAccount(player); }

    @Override public boolean createPlayerAccount(String name) { return createPlayerAccount(byName(name)); }
    @Override public boolean createPlayerAccount(OfflinePlayer player) {
        return eco.ensureAccount(player.getUniqueId(), player.getName());
    }
    @Override public boolean createPlayerAccount(String name, String world) { return createPlayerAccount(name); }
    @Override public boolean createPlayerAccount(OfflinePlayer player, String world) { return createPlayerAccount(player); }

    // ---- Kontostand

    @Override public double getBalance(String name) { return getBalance(byName(name)); }
    @Override public double getBalance(OfflinePlayer player) { return eco.balance(player.getUniqueId()) / 100.0; }
    @Override public double getBalance(String name, String world) { return getBalance(name); }
    @Override public double getBalance(OfflinePlayer player, String world) { return getBalance(player); }

    @Override public boolean has(String name, double amount) { return has(byName(name), amount); }
    @Override public boolean has(OfflinePlayer player, double amount) {
        return eco.balance(player.getUniqueId()) >= EconomyManager.toCents(amount);
    }
    @Override public boolean has(String name, String world, double amount) { return has(name, amount); }
    @Override public boolean has(OfflinePlayer player, String world, double amount) { return has(player, amount); }

    // ---- Abheben / Einzahlen

    @Override public EconomyResponse withdrawPlayer(String name, double amount) { return withdraw(byName(name), amount); }
    @Override public EconomyResponse withdrawPlayer(OfflinePlayer player, double amount) { return withdraw(player, amount); }
    @Override public EconomyResponse withdrawPlayer(String name, String world, double amount) { return withdraw(byName(name), amount); }
    @Override public EconomyResponse withdrawPlayer(OfflinePlayer player, String world, double amount) { return withdraw(player, amount); }

    @Override public EconomyResponse depositPlayer(String name, double amount) { return deposit(byName(name), amount); }
    @Override public EconomyResponse depositPlayer(OfflinePlayer player, double amount) { return deposit(player, amount); }
    @Override public EconomyResponse depositPlayer(String name, String world, double amount) { return deposit(byName(name), amount); }
    @Override public EconomyResponse depositPlayer(OfflinePlayer player, String world, double amount) { return deposit(player, amount); }

    // ---- Banken (nicht unterstützt)

    @Override public EconomyResponse createBank(String name, String player) { return bankUnsupported(); }
    @Override public EconomyResponse createBank(String name, OfflinePlayer player) { return bankUnsupported(); }
    @Override public EconomyResponse deleteBank(String name) { return bankUnsupported(); }
    @Override public EconomyResponse bankBalance(String name) { return bankUnsupported(); }
    @Override public EconomyResponse bankHas(String name, double amount) { return bankUnsupported(); }
    @Override public EconomyResponse bankWithdraw(String name, double amount) { return bankUnsupported(); }
    @Override public EconomyResponse bankDeposit(String name, double amount) { return bankUnsupported(); }
    @Override public EconomyResponse isBankOwner(String name, String player) { return bankUnsupported(); }
    @Override public EconomyResponse isBankOwner(String name, OfflinePlayer player) { return bankUnsupported(); }
    @Override public EconomyResponse isBankMember(String name, String player) { return bankUnsupported(); }
    @Override public EconomyResponse isBankMember(String name, OfflinePlayer player) { return bankUnsupported(); }
    @Override public List<String> getBanks() { return List.of(); }
}
