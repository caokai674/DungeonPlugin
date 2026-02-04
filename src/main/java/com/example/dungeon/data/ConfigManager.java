package com.example.dungeon.data;

import com.example.dungeon.DungeonPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Configuration manager for main config.yml
 */
public class ConfigManager {

    private final DungeonPlugin plugin;
    private FileConfiguration config;

    // Cached config values
    private boolean debug;
    private String deathMode;
    private boolean keepInventory;
    private boolean failPenaltyEnabled;
    private int failCooldown;
    private int copyTimeout;
    private boolean cleanupOnStartup;
    private int deleteDelay;
    private int defaultBorderSize;
    private String worldGenerator;

    // Monster spawn settings
    private int spawnRadius;
    private int spawnMinRadius;
    private int spawnDelay;

    // Layer settings
    private boolean layerRestoration;

    public ConfigManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    /**
     * Reload configuration from disk
     */
    public void reload() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        this.config = plugin.getConfig();
        loadValues();
    }

    /**
     * Load and cache configuration values
     */
    private void loadValues() {
        this.debug = config.getBoolean("general.debug", false);
        this.deathMode = config.getString("death_handling.mode", "FAIL");
        this.keepInventory = config.getBoolean("death_handling.keep_inventory", false);
        this.failPenaltyEnabled = config.getBoolean("death_handling.fail_penalty.enabled", true);
        this.failCooldown = config.getInt("death_handling.fail_penalty.cooldown", 300);
        this.copyTimeout = config.getInt("instance.copy_timeout", 60);
        this.cleanupOnStartup = config.getBoolean("instance.cleanup_on_startup", true);
        this.deleteDelay = config.getInt("instance.delete_delay", 30);
        this.defaultBorderSize = config.getInt("world.default_border_size", 100);
        this.worldGenerator = config.getString("world.generator", "");

        // Monster spawn settings
        this.spawnRadius = config.getInt("monster.spawn_radius", 15);
        this.spawnMinRadius = config.getInt("monster.spawn_min_radius", 5);
        this.spawnDelay = config.getInt("monster.spawn_delay", 20);

        // Layer settings
        this.layerRestoration = config.getBoolean("layers.restoration_enabled", false);
    }

    /**
     * Save configuration to disk
     */
    public void save() {
        try {
            config.save(new File(plugin.getDataFolder(), "config.yml"));
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save config.yml: " + e.getMessage());
        }
    }

    // Getters

    public boolean isDebug() {
        return debug;
    }

    public String getDeathMode() {
        return deathMode;
    }

    public boolean isKeepInventory() {
        return keepInventory;
    }

    public boolean isFailPenaltyEnabled() {
        return failPenaltyEnabled;
    }

    public int getFailCooldown() {
        return failCooldown;
    }

    public int getCopyTimeout() {
        return copyTimeout;
    }

    public boolean isCleanupOnStartup() {
        return cleanupOnStartup;
    }

    public int getDeleteDelay() {
        return deleteDelay;
    }

    public int getDefaultBorderSize() {
        return defaultBorderSize;
    }

    /**
     * Get world generator. Empty string means void world (uses plugin's built-in generator)
     */
    public String getWorldGenerator() {
        return worldGenerator;
    }

    /**
     * Get the actual generator string to use for Multiverse.
     * Returns "DungeonPlugin" for void world when config is empty.
     * This uses the plugin's built-in VoidGenerator.
     */
    public String getEffectiveWorldGenerator() {
        if (worldGenerator == null || worldGenerator.isEmpty()) {
            return "DungeonPlugin";
        }
        return worldGenerator;
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public int getSpawnRadius() {
        return spawnRadius;
    }

    public int getSpawnMinRadius() {
        return spawnMinRadius;
    }

    public int getSpawnDelay() {
        return spawnDelay;
    }

    public boolean isLayerRestoration() {
        return layerRestoration;
    }
}
