package com.example.dungeon.manager;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.Dungeon;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Dungeon manager - handles dungeon configurations
 */
public class DungeonManager {

    private final DungeonPlugin plugin;
    private final File dungeonsFile;
    private FileConfiguration dungeonsConfig;
    private final Map<String, Dungeon> dungeons;

    public DungeonManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.dungeonsFile = new File(plugin.getDataFolder(), "dungeons.yml");
        this.dungeons = new HashMap<>();
        loadDungeons();
    }

    /**
     * Load all dungeons from configuration
     */
    private void loadDungeons() {
        if (!dungeonsFile.exists()) {
            plugin.saveResource("dungeons.yml", false);
        }

        dungeonsConfig = YamlConfiguration.loadConfiguration(dungeonsFile);
        dungeons.clear();

        ConfigurationSection dungeonsSection = dungeonsConfig.getConfigurationSection("dungeons");
        if (dungeonsSection == null) {
            plugin.getLogger().warning("No dungeons section found in dungeons.yml");
            return;
        }

        for (String dungeonId : dungeonsSection.getKeys(false)) {
            ConfigurationSection dungeonSection = dungeonsSection.getConfigurationSection(dungeonId);
            if (dungeonSection != null) {
                try {
                    Dungeon dungeon = Dungeon.fromConfig(dungeonId, dungeonSection);
                    dungeons.put(dungeonId, dungeon);
                    plugin.getLogger().info("Loaded dungeon: " + dungeonId);
                } catch (Exception e) {
                    plugin.getLogger().severe("Failed to load dungeon " + dungeonId + ": " + e.getMessage());
                }
            }
        }

        plugin.getLogger().info("Loaded " + dungeons.size() + " dungeons.");
    }

    /**
     * Reload dungeons from disk
     */
    public void reloadDungeons() {
        loadDungeons();
    }

    /**
     * Get a dungeon by ID
     */
    public Dungeon getDungeon(String id) {
        return dungeons.get(id);
    }

    /**
     * Get all dungeon IDs
     */
    public Set<String> getDungeonIds() {
        return dungeons.keySet();
    }

    /**
     * Get all dungeons
     */
    public Collection<Dungeon> getAllDungeons() {
        return dungeons.values();
    }

    /**
     * Check if a dungeon exists
     */
    public boolean exists(String id) {
        return dungeons.containsKey(id);
    }

    /**
     * Create a new dungeon configuration
     */
    public boolean createDungeon(String id, String worldName) {
        if (dungeons.containsKey(id)) {
            return false;
        }

        // Create configuration section
        ConfigurationSection dungeonsSection = dungeonsConfig.getConfigurationSection("dungeons");
        if (dungeonsSection == null) {
            dungeonsSection = dungeonsConfig.createSection("dungeons");
        }

        ConfigurationSection newDungeon = dungeonsSection.createSection(id);
        newDungeon.set("display_name", "&6" + id);
        newDungeon.set("description", "A new dungeon");
        newDungeon.set("world_name", worldName);
        newDungeon.set("border_size", plugin.getConfigManager().getDefaultBorderSize());
        newDungeon.set("time_limit", 300);
        newDungeon.set("inventory_slots", 9);
        newDungeon.set("spawn_location", "0,64,0");

        // Save and reload
        saveDungeonsConfig();
        loadDungeons();

        return true;
    }

    /**
     * Delete a dungeon configuration
     */
    public boolean deleteDungeon(String id) {
        if (!dungeons.containsKey(id)) {
            return false;
        }

        ConfigurationSection dungeonsSection = dungeonsConfig.getConfigurationSection("dungeons");
        if (dungeonsSection != null) {
            dungeonsSection.set(id, null);
        }

        saveDungeonsConfig();
        dungeons.remove(id);

        return true;
    }

    /**
     * Update dungeon spawn location
     */
    public void updateSpawnLocation(String id, String location) {
        Dungeon dungeon = dungeons.get(id);
        if (dungeon == null) {
            return;
        }

        dungeon.setSpawnLocation(location);

        ConfigurationSection dungeonsSection = dungeonsConfig.getConfigurationSection("dungeons");
        if (dungeonsSection != null) {
            ConfigurationSection dungeonSection = dungeonsSection.getConfigurationSection(id);
            if (dungeonSection != null) {
                dungeonSection.set("spawn_location", location);
                saveDungeonsConfig();
            }
        }
    }

    /**
     * Update dungeon border size
     */
    public void updateBorderSize(String id, int size) {
        Dungeon dungeon = dungeons.get(id);
        if (dungeon == null) {
            return;
        }

        dungeon.setBorderSize(size);

        ConfigurationSection dungeonsSection = dungeonsConfig.getConfigurationSection("dungeons");
        if (dungeonsSection != null) {
            ConfigurationSection dungeonSection = dungeonsSection.getConfigurationSection(id);
            if (dungeonSection != null) {
                dungeonSection.set("border_size", size);
                saveDungeonsConfig();
            }
        }
    }

    /**
     * Save dungeons configuration to disk
     */
    private void saveDungeonsConfig() {
        try {
            dungeonsConfig.save(dungeonsFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save dungeons.yml: " + e.getMessage());
        }
    }
}
