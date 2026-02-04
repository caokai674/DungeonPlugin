package com.example.dungeon.data.models;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dungeon data model
 * Represents a dungeon configuration
 */
public class Dungeon {

    private final String id;
    private String displayName;
    private String description;
    private String worldName;
    private int borderSize;
    private int timeLimit;
    private int inventorySlots;
    private String spawnLocation;

    // Multi-layer config
    private boolean layersEnabled;
    private DungeonLayer upperLayer;
    private DungeonLayer lowerLayer;

    // Single layer monsters
    private List<MonsterConfig> monsters;

    // Buffs
    private List<BuffConfig> buffs;

    // Rewards
    private Map<String, Map<String, RewardTier>> rewards;

    // Prerequisite
    private String prerequisite;

    public Dungeon(String id) {
        this.id = id;
        this.monsters = new ArrayList<>();
        this.buffs = new ArrayList<>();
        this.rewards = new HashMap<>();
    }

    /**
     * Load dungeon from configuration section
     */
    public static Dungeon fromConfig(String id, ConfigurationSection section) {
        Dungeon dungeon = new Dungeon(id);

        dungeon.displayName = section.getString("display_name", id);
        dungeon.description = section.getString("description", "");
        dungeon.worldName = section.getString("world_name", id);
        dungeon.borderSize = section.getInt("border_size", 100);
        dungeon.timeLimit = section.getInt("time_limit", 300);
        dungeon.inventorySlots = section.getInt("inventory_slots", 9);
        dungeon.spawnLocation = section.getString("spawn_location", "0,64,0");
        dungeon.prerequisite = section.getString("prerequisite");

        // Load layers
        ConfigurationSection layersSection = section.getConfigurationSection("layers");
        if (layersSection != null) {
            dungeon.layersEnabled = layersSection.getBoolean("enabled", false);
            if (dungeon.layersEnabled) {
                ConfigurationSection upperSection = layersSection.getConfigurationSection("upper");
                if (upperSection != null) {
                    dungeon.upperLayer = DungeonLayer.fromConfig(upperSection);
                }
                ConfigurationSection lowerSection = layersSection.getConfigurationSection("lower");
                if (lowerSection != null) {
                    dungeon.lowerLayer = DungeonLayer.fromConfig(lowerSection);
                }
            }
        }

        // Load single layer monsters
        List<Map<?, ?>> monstersList = section.getMapList("monsters");
        for (Map<?, ?> monsterMap : monstersList) {
            dungeon.monsters.add(MonsterConfig.fromMap(monsterMap));
        }

        // Load buffs
        List<Map<?, ?>> buffsList = section.getMapList("buffs");
        for (Map<?, ?> buffMap : buffsList) {
            dungeon.buffs.add(BuffConfig.fromMap(buffMap));
        }

        // Load rewards
        ConfigurationSection rewardsSection = section.getConfigurationSection("rewards");
        if (rewardsSection != null) {
            dungeon.rewards = loadRewards(rewardsSection);
        }

        return dungeon;
    }

    private static Map<String, Map<String, RewardTier>> loadRewards(ConfigurationSection section) {
        Map<String, Map<String, RewardTier>> rewards = new HashMap<>();

        for (String clearType : section.getKeys(false)) {
            ConfigurationSection clearSection = section.getConfigurationSection(clearType);
            if (clearSection != null) {
                Map<String, RewardTier> grades = new HashMap<>();
                for (String grade : clearSection.getKeys(false)) {
                    ConfigurationSection gradeSection = clearSection.getConfigurationSection(grade);
                    if (gradeSection != null) {
                        grades.put(grade, RewardTier.fromConfig(gradeSection));
                    }
                }
                rewards.put(clearType, grades);
            }
        }

        return rewards;
    }

    /**
     * Get spawn location as Location object
     */
    public Location getSpawnLocationAsLocation(org.bukkit.World world) {
        return parseLocation(spawnLocation, world);
    }

    /**
     * Parse location string to Location object
     */
    public static Location parseLocation(String locationStr, org.bukkit.World world) {
        if (locationStr == null || locationStr.isEmpty()) {
            return world.getSpawnLocation();
        }
        String[] parts = locationStr.split(",");
        if (parts.length >= 3) {
            try {
                double x = Double.parseDouble(parts[0].trim());
                double y = Double.parseDouble(parts[1].trim());
                double z = Double.parseDouble(parts[2].trim());
                float yaw = parts.length > 3 ? Float.parseFloat(parts[3].trim()) : 0;
                float pitch = parts.length > 4 ? Float.parseFloat(parts[4].trim()) : 0;
                return new Location(world, x, y, z, yaw, pitch);
            } catch (NumberFormatException e) {
                return world.getSpawnLocation();
            }
        }
        return world.getSpawnLocation();
    }

    /**
     * Get the template world name
     */
    public String getTemplateWorldName() {
        return "dungeon_template_" + worldName;
    }

    // Getters

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public String getWorldName() {
        return worldName;
    }

    public int getBorderSize() {
        return borderSize;
    }

    public int getTimeLimit() {
        return timeLimit;
    }

    public int getInventorySlots() {
        return inventorySlots;
    }

    public String getSpawnLocation() {
        return spawnLocation;
    }

    public boolean isLayersEnabled() {
        return layersEnabled;
    }

    public DungeonLayer getUpperLayer() {
        return upperLayer;
    }

    public DungeonLayer getLowerLayer() {
        return lowerLayer;
    }

    public List<MonsterConfig> getMonsters() {
        return monsters;
    }

    public List<BuffConfig> getBuffs() {
        return buffs;
    }

    public Map<String, Map<String, RewardTier>> getRewards() {
        return rewards;
    }

    public String getPrerequisite() {
        return prerequisite;
    }

    // Setters

    public void setSpawnLocation(String spawnLocation) {
        this.spawnLocation = spawnLocation;
    }

    public void setBorderSize(int borderSize) {
        this.borderSize = borderSize;
    }
}
