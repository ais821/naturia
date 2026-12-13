package de.naturia.command;

import de.naturia.NaturiaPlugin;
import de.naturia.economy.EconomyManager;
import de.naturia.economy.EconomyManager.Result;
import de.naturia.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /balance, /pay, /baltop, /transactions, /eco */
public final class EconomyCommands implements TabExecutor {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM. HH:mm").withZone(ZoneId.systemDefault());

    private final NaturiaPlugin plugin;
    private final EconomyManager eco;
    private final Messages msg;

    public EconomyCommands(NaturiaPlugin plugin) {
        this.plugin = plugin;
        this.eco = plugin.economy();
        this.msg = plugin.messages();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "balance" -> balance(sender, args);
            case "pay" -> pay(sender, args);
            case "baltop" -> baltop(sender);
            case "transactions" -> transactions(sender);
            case "eco" -> admin(sender, args);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void balance(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                msg.send(sender, "general.players-only");
                return;
            }
            msg.send(player, "economy.balance-self", "amount", eco.format(eco.balance(player.getUniqueId())));
            return;
        }
        if (!sender.hasPermission("naturia.balance.others")) {
            msg.send(sender, "general.usage", "usage", "/balance");
            return;
        }
        UUID target = eco.findByName(args[0]);
        if (target == null) {
            msg.send(sender, "economy.no-account");
            return;
        }
        msg.send(sender, "economy.balance-other", "player", eco.name(target), "amount", eco.format(eco.balance(target)));
    }

    private void pay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            msg.send(sender, "general.players-only");
            return;
        }
        if (args.length != 2) {
            msg.send(player, "general.usage", "usage", "/pay <Spieler> <Betrag>");
            return;
        }
        UUID target = eco.findByName(args[0]);
        if (target == null) {
            msg.send(player, "economy.no-account");
            return;
        }
        if (target.equals(player.getUniqueId())) {
            msg.send(player, "economy.pay-self");
            return;
        }
        long amount = parseCents(args[1]);
        if (amount <= 0) {
            msg.send(player, "general.invalid-amount");
            return;
        }
        long min = EconomyManager.toCents(plugin.getConfig().getDouble("economy.min-pay", 1.0));
        if (amount < min) {
            msg.send(player, "economy.pay-too-low", "amount", eco.format(min));
            return;
        }
        double percent = Math.max(0, plugin.getConfig().getDouble("economy.pay-fee-percent", 0));
        long fee = Math.round(amount * percent / 100.0);
        Result result = eco.transfer(player.getUniqueId(), target, amount, fee);
        switch (result) {
            case OK -> {
                msg.send(player, "economy.pay-sent", "amount", eco.format(amount),
                        "player", eco.name(target), "fee", eco.format(fee));
                Player online = Bukkit.getPlayer(target);
                if (online != null) {
                    msg.send(online, "economy.pay-received", "amount", eco.format(amount - fee),
                            "player", player.getName());
                }
            }
            case INSUFFICIENT -> msg.send(player, "economy.insufficient");
            case NO_ACCOUNT -> msg.send(player, "economy.no-account");
            case INVALID -> msg.send(player, "economy.pay-failed");
        }
    }

    private void baltop(CommandSender sender) {
        msg.sendPlain(sender, "economy.baltop-header");
        int rank = 1;
        for (Map.Entry<UUID, Long> entry : eco.top(10)) {
            msg.sendPlain(sender, "economy.baltop-line", "rank", rank++,
                    "player", eco.name(entry.getKey()), "amount", eco.format(entry.getValue()));
        }
    }

    private void transactions(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            msg.send(sender, "general.players-only");
            return;
        }
        UUID self = player.getUniqueId();
        eco.history(self, 10).whenComplete((rows, error) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) {
                        msg.send(player, "general.db-error");
                        return;
                    }
                    if (rows.isEmpty()) {
                        msg.send(player, "economy.tx-empty");
                        return;
                    }
                    msg.sendPlain(player, "economy.tx-header");
                    String serverName = msg.raw("economy.server-name");
                    for (EconomyManager.TxRow row : rows) {
                        String date = DATE.format(Instant.ofEpochMilli(row.timestamp()));
                        if (self.equals(row.to())) {
                            String from = row.from() == null ? serverName : eco.name(row.from());
                            msg.sendPlain(player, "economy.tx-in", "date", date,
                                    "amount", eco.format(row.amount()), "player", from);
                        } else {
                            String to = row.to() == null ? serverName : eco.name(row.to());
                            msg.sendPlain(player, "economy.tx-out", "date", date,
                                    "amount", eco.format(row.amount()), "player", to);
                        }
                    }
                }));
    }

    private void admin(CommandSender sender, String[] args) {
        if (args.length != 3) {
            msg.send(sender, "general.usage", "usage", "/eco <give|take|set> <Spieler> <Betrag>");
            return;
        }
        UUID target = eco.findByName(args[1]);
        if (target == null) {
            msg.send(sender, "economy.no-account");
            return;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        long cents = parseCents(args[2]);
        if (cents < 0 || (!action.equals("set") && cents == 0)) {
            msg.send(sender, "general.invalid-amount");
            return;
        }
        String note = "Admin: " + sender.getName();
        Result result = switch (action) {
            case "give" -> eco.deposit(target, cents, "ADMIN_GIVE", note);
            case "take" -> eco.withdraw(target, cents, "ADMIN_TAKE", note);
            case "set" -> eco.setBalance(target, cents, note);
            default -> null;
        };
        if (result == null) {
            msg.send(sender, "general.usage", "usage", "/eco <give|take|set> <Spieler> <Betrag>");
        } else if (result == Result.OK) {
            msg.send(sender, "economy.eco-done", "player", eco.name(target), "amount", eco.format(eco.balance(target)));
        } else {
            msg.send(sender, "economy.eco-failed");
        }
    }

    /** Betrag in Cent oder -1 bei ungültiger Eingabe. */
    private static long parseCents(String input) {
        try {
            double value = Double.parseDouble(input.replace(',', '.'));
            if (!Double.isFinite(value) || value < 0 || value > 1_000_000_000_000.0) {
                return -1;
            }
            return Math.round(value * 100.0);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("eco") && args.length == 1) {
            return filter(List.of("give", "take", "set"), args[0]);
        }
        boolean playerArg = (name.equals("eco") && args.length == 2)
                || ((name.equals("pay") || name.equals("balance")) && args.length == 1);
        return playerArg ? filter(eco.accountNames(), args[args.length - 1]) : List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
