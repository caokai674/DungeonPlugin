package com.example.dungeon.data;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.*;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Configuration validator
 * Validates dungeon configurations on startup
 */
public class ConfigValidator {

    private final DungeonPlugin plugin;
    private final List<String> errors;
    private final List<String> warnings;

    public ConfigValidator(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.errors = new ArrayList<>();
        this.warnings = new ArrayList<>();
    }

    /**
     * Validate all dungeon configurations
     * @return true if validation passed (no critical errors)
     */
    public boolean validateAllDungeons() {
        errors.clear();
        warnings.clear();

        java.util.Collection<Dungeon> dungeons = plugin.getDungeonManager().getAllDungeons();

        if (dungeons.isEmpty()) {
            warnings.add("No dungeons configured in dungeons.yml");
            return true; // Not an error
        }

        for (Dungeon dungeon : dungeons) {
            validateDungeon(dungeon);
        }

        // Print results
        if (!warnings.isEmpty()) {
            plugin.getLogger().warning("=== Configuration Warnings ===");
            for (String warning : warnings) {
                plugin.getLogger().warning("  " + warning);
            }
        }

        if (!errors.isEmpty()) {
            plugin.getLogger().severe("=== Configuration Errors ===");
            for (String error : errors) {
                plugin.getLogger().severe("  " + error);
            }
            return false;
        }

        plugin.getLogger().info("Configuration validation passed (" + dungeons.size() + " dungeons)");
        return true;
    }

    /**
     * Validate a single dungeon configuration
     */
    private void validateDungeon(Dungeon dungeon) {
        String id = dungeon.getId();

        // Validate basic fields
        if (dungeon.getDisplayName() == null || dungeon.getDisplayName().isEmpty()) {
            warnings.add("[" + id + "] Missing display_name, using ID as fallback");
        }

        if (dungeon.getWorldName() == null || dungeon.getWorldName().isEmpty()) {
            errors.add("[" + id + "] Missing world_name");
        }

        // Validate time limit
        if (dungeon.getTimeLimit() <= 0) {
            errors.add("[" + id + "] Invalid time_limit: " + dungeon.getTimeLimit() + " (must be > 0)");
        } else if (dungeon.getTimeLimit() < 30) {
            warnings.add("[" + id + "] Very short time_limit: " + dungeon.getTimeLimit() + " seconds");
        } else if (dungeon.getTimeLimit() > 3600) {
            warnings.add("[" + id + "] Very long time_limit: " + dungeon.getTimeLimit() + " seconds (1 hour+)");
        }

        // Validate inventory slots
        if (dungeon.getInventorySlots() < 0 || dungeon.getInventorySlots() > 36) {
            errors.add("[" + id + "] Invalid inventory_slots: " + dungeon.getInventorySlots() + " (must be 0-36)");
        }

        // Validate border size
        if (dungeon.getBorderSize() <= 0) {
            errors.add("[" + id + "] Invalid border_size: " + dungeon.getBorderSize() + " (must be > 0)");
        } else if (dungeon.getBorderSize() < 20) {
            warnings.add("[" + id + "] Very small border_size: " + dungeon.getBorderSize());
        }

        // Validate layers
        if (dungeon.isLayersEnabled()) {
            validateLayer(id, "upper", dungeon.getUpperLayer());
            validateLayer(id, "lower", dungeon.getLowerLayer());
        } else {
            // Validate single-layer monsters
            validateMonsters(id, "main", dungeon.getMonsters());
        }

        // Validate buffs
        if (dungeon.getBuffs() == null || dungeon.getBuffs().isEmpty()) {
            warnings.add("[" + id + "] No buffs configured");
        } else if (dungeon.getBuffs().size() < 3) {
            warnings.add("[" + id + "] Less than 3 buffs configured (" + dungeon.getBuffs().size() + ")");
        }

        // Validate rewards
        validateRewards(id, dungeon);

        // Validate prerequisite
        if (dungeon.getPrerequisite() != null && !dungeon.getPrerequisite().isEmpty()) {
            if (plugin.getDungeonManager().getDungeon(dungeon.getPrerequisite()) == null) {
                errors.add("[" + id + "] Prerequisite dungeon '" + dungeon.getPrerequisite() + "' does not exist");
            }
        }
    }

    /**
     * Validate a layer configuration
     */
    private void validateLayer(String dungeonId, String layerName, DungeonLayer layer) {
        if (layer == null) {
            errors.add("[" + dungeonId + "] Layer '" + layerName + "' is enabled but not configured");
            return;
        }

        if (layer.getSpawnLocation() == null) {
            errors.add("[" + dungeonId + "." + layerName + "] Missing spawn_location");
        }

        validateMonsters(dungeonId, layerName, layer.getMonsters());
    }

    /**
     * Validate monsters configuration
     */
    private void validateMonsters(String dungeonId, String section, List<MonsterConfig> monsters) {
        if (monsters == null || monsters.isEmpty()) {
            warnings.add("[" + dungeonId + "." + section + "] No monsters configured");
            return;
        }

        for (int i = 0; i < monsters.size(); i++) {
            MonsterConfig monster = monsters.get(i);
            String location = dungeonId + "." + section + ".monsters[" + i + "]";

            if (monster.getType() == null || monster.getType().isEmpty()) {
                errors.add("[" + location + "] Missing monster type");
                continue;
            }

            // Check if it's a MythicMobs mob or vanilla
            if (!monster.getType().startsWith("mythic:")) {
                // Validate vanilla mob type
                try {
                    EntityType.valueOf(monster.getType().toUpperCase());
                } catch (IllegalArgumentException e) {
                    errors.add("[" + location + "] Invalid mob type: " + monster.getType());
                }
            }

            if (monster.getAmount() <= 0) {
                errors.add("[" + location + "] Invalid amount: " + monster.getAmount() + " (must be > 0)");
            } else if (monster.getAmount() > 100) {
                warnings.add("[" + location + "] Large amount of mobs: " + monster.getAmount());
            }
        }
    }

    /**
     * Validate rewards configuration
     */
    private void validateRewards(String dungeonId, Dungeon dungeon) {
        Map<String, Map<String, RewardTier>> rewards = dungeon.getRewards();

        if (rewards == null || rewards.isEmpty()) {
            warnings.add("[" + dungeonId + "] No rewards configured");
            return;
        }

        Map<String, RewardTier> firstClear = rewards.get("first_clear");
        if (firstClear == null || firstClear.isEmpty()) {
            warnings.add("[" + dungeonId + "] No first_clear rewards configured");
        } else {
            for (String grade : firstClear.keySet()) {
                validateRewardTier(dungeonId, "first_clear." + grade, firstClear.get(grade));
            }
        }

        Map<String, RewardTier> repeatClear = rewards.get("repeat_clear");
        if (repeatClear == null || repeatClear.isEmpty()) {
            warnings.add("[" + dungeonId + "] No repeat_clear rewards configured");
        } else {
            for (String grade : repeatClear.keySet()) {
                validateRewardTier(dungeonId, "repeat_clear." + grade, repeatClear.get(grade));
            }
        }
    }

    /**
     * Validate a reward tier
     */
    private void validateRewardTier(String dungeonId, String path, RewardTier tier) {
        if (tier == null) {
            errors.add("[" + dungeonId + "." + path + "] Reward tier is null");
            return;
        }

        if (tier.getTimeThreshold() < 0) {
            errors.add("[" + dungeonId + "." + path + "] Invalid time_threshold: " + tier.getTimeThreshold());
        }

        if ((tier.getItems() == null || tier.getItems().isEmpty()) &&
            (tier.getCommands() == null || tier.getCommands().isEmpty())) {
            warnings.add("[" + dungeonId + "." + path + "] No items or commands configured");
        }
    }

    /**
     * Get validation errors
     */
    public List<String> getErrors() {
        return new ArrayList<>(errors);
    }

    /**
     * Get validation warnings
     */
    public List<String> getWarnings() {
        return new ArrayList<>(warnings);
    }

    /**
     * Check if there are any errors
     */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }
}
