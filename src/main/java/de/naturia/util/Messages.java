package de.naturia.util;

import de.naturia.NaturiaPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Lädt messages.yml und baut MiniMessage-Komponenten mit Platzhaltern. */
public final class Messages {
    private final NaturiaPlugin plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();
    private FileConfiguration config;

    public Messages(NaturiaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        config = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource("messages.yml")) {
            if (in != null) {
                config.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Standard-Nachrichten konnten nicht geladen werden: " + e.getMessage());
        }
    }

    public String raw(String key) {
        String value = config.getString(key);
        return value == null ? "<red>Fehlende Nachricht: " + key : value;
    }

    /** Nachricht ohne Prefix. pairs = Name, Wert, Name, Wert ... */
    public Component component(String key, Object... pairs) {
        String text = raw(key);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            text = text.replace("{" + pairs[i] + "}", mm.escapeTags(String.valueOf(pairs[i + 1])));
        }
        return mm.deserialize(text);
    }

    public Component prefixed(String key, Object... pairs) {
        return mm.deserialize(raw("prefix")).append(component(key, pairs));
    }

    public void send(CommandSender to, String key, Object... pairs) {
        to.sendMessage(prefixed(key, pairs));
    }

    public void sendPlain(CommandSender to, String key, Object... pairs) {
        to.sendMessage(component(key, pairs));
    }
}
