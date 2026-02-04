package com.example.dungeon.data;

import com.example.dungeon.DungeonPlugin;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Message manager for messages.yml
 */
public class MessageManager {

    private final DungeonPlugin plugin;
    private final File messagesFile;
    private FileConfiguration messagesConfig;
    private String prefix;

    // Message cache
    private final Map<String, String> messageCache = new HashMap<>();

    public MessageManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.messagesFile = new File(plugin.getDataFolder(), "messages.yml");
        reload();
    }

    /**
     * Reload messages from disk
     */
    public void reload() {
        if (!messagesFile.exists()) {
            plugin.saveResource("messages.yml", false);
        }

        messagesConfig = YamlConfiguration.loadConfiguration(messagesFile);

        // Load defaults from jar
        InputStream defaultStream = plugin.getResource("messages.yml");
        if (defaultStream != null) {
            YamlConfiguration defaultConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaultStream, StandardCharsets.UTF_8));
            messagesConfig.setDefaults(defaultConfig);
        }

        // Clear and reload cache
        messageCache.clear();
        this.prefix = colorize(messagesConfig.getString("prefix", "&8[&6地下城&8] "));
    }

    /**
     * Get a message by path
     */
    public String get(String path) {
        return messageCache.computeIfAbsent(path, p -> {
            String message = messagesConfig.getString(p);
            if (message == null) {
                plugin.getLogger().warning("Missing message: " + p);
                return "&cMissing message: " + p;
            }
            return colorize(message);
        });
    }

    /**
     * Get a message with prefix
     */
    public String getWithPrefix(String path) {
        return prefix + get(path);
    }

    /**
     * Get a message with placeholders replaced
     */
    public String get(String path, String... replacements) {
        String message = get(path);
        for (int i = 0; i < replacements.length - 1; i += 2) {
            message = message.replace("{" + replacements[i] + "}", replacements[i + 1]);
        }
        return message;
    }

    /**
     * Get a message with prefix and placeholders
     */
    public String getWithPrefix(String path, String... replacements) {
        return prefix + get(path, replacements);
    }

    /**
     * Convert color codes to actual colors
     */
    public static String colorize(String message) {
        if (message == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    /**
     * Get the prefix
     */
    public String getPrefix() {
        return prefix;
    }
}
