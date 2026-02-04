package com.example.dungeon.prerequisite;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.Dungeon;
import com.example.dungeon.data.models.PlayerProgress;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Prerequisite checker for dungeons
 * Manages dungeon unlock requirements and progression chains
 */
public class PrerequisiteChecker {

    private final DungeonPlugin plugin;

    public PrerequisiteChecker(DungeonPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Check if a player can enter a dungeon
     *
     * @param player the player to check
     * @param dungeon the dungeon to enter
     * @return true if player meets prerequisites, false otherwise
     */
    public boolean canEnterDungeon(Player player, Dungeon dungeon) {
        String prerequisite = dungeon.getPrerequisite();

        // No prerequisite - always accessible
        if (prerequisite == null || prerequisite.isEmpty()) {
            return true;
        }

        // Check if player has completed prerequisite
        PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);
        return progress.hasCompleted(prerequisite);
    }

    /**
     * Get the prerequisite dungeon for a given dungeon
     *
     * @param dungeon the dungeon to check
     * @return the prerequisite dungeon, or null if none
     */
    public Dungeon getPrerequisite(Dungeon dungeon) {
        String prerequisiteId = dungeon.getPrerequisite();
        if (prerequisiteId == null || prerequisiteId.isEmpty()) {
            return null;
        }

        return plugin.getDungeonManager().getDungeon(prerequisiteId);
    }

    /**
     * Get all dungeons that unlock after completing a given dungeon
     *
     * @param dungeonId the completed dungeon ID
     * @return list of dungeons that become unlocked
     */
    public List<Dungeon> getUnlockedDungeons(String dungeonId) {
        List<Dungeon> unlocked = new ArrayList<>();

        for (Dungeon dungeon : plugin.getDungeonManager().getAllDungeons()) {
            if (dungeonId.equals(dungeon.getPrerequisite())) {
                unlocked.add(dungeon);
            }
        }

        return unlocked;
    }

    /**
     * Get all dungeons currently available to a player
     *
     * @param player the player to check
     * @return list of accessible dungeons
     */
    public List<Dungeon> getAccessibleDungeons(Player player) {
        List<Dungeon> accessible = new ArrayList<>();
        PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);

        for (Dungeon dungeon : plugin.getDungeonManager().getAllDungeons()) {
            if (canEnterDungeon(player, dungeon)) {
                accessible.add(dungeon);
            }
        }

        return accessible;
    }

    /**
     * Get all dungeons that are locked for a player
     *
     * @param player the player to check
     * @return list of locked dungeons
     */
    public List<Dungeon> getLockedDungeons(Player player) {
        List<Dungeon> locked = new ArrayList<>();

        for (Dungeon dungeon : plugin.getDungeonManager().getAllDungeons()) {
            if (!canEnterDungeon(player, dungeon)) {
                locked.add(dungeon);
            }
        }

        return locked;
    }

    /**
     * Get the prerequisite chain for a dungeon
     * Returns the full chain from start to this dungeon
     *
     * @param dungeon the end dungeon
     * @return list of dungeons in prerequisite chain
     */
    public List<Dungeon> getPrerequisiteChain(Dungeon dungeon) {
        List<Dungeon> chain = new ArrayList<>();
        Set<String> visited = new HashSet<>(); // Prevent infinite loops

        Dungeon current = dungeon;
        while (current != null && !visited.contains(current.getId())) {
            chain.add(0, current); // Add to beginning
            visited.add(current.getId());

            // Get prerequisite
            String prereqId = current.getPrerequisite();
            if (prereqId == null || prereqId.isEmpty()) {
                break;
            }

            current = plugin.getDungeonManager().getDungeon(prereqId);
        }

        return chain;
    }

    /**
     * Validate dungeon prerequisite configuration
     * Check for circular dependencies and invalid references
     *
     * @return list of validation errors (empty if valid)
     */
    public List<String> validatePrerequisites() {
        List<String> errors = new ArrayList<>();

        for (Dungeon dungeon : plugin.getDungeonManager().getAllDungeons()) {
            String prerequisite = dungeon.getPrerequisite();

            if (prerequisite == null || prerequisite.isEmpty()) {
                continue;
            }

            // Check if prerequisite exists
            Dungeon prereqDungeon = plugin.getDungeonManager().getDungeon(prerequisite);
            if (prereqDungeon == null) {
                errors.add("Dungeon '" + dungeon.getId() + "' has invalid prerequisite: '" + prerequisite + "' (not found)");
                continue;
            }

            // Check for self-reference
            if (prerequisite.equals(dungeon.getId())) {
                errors.add("Dungeon '" + dungeon.getId() + "' has itself as prerequisite (circular dependency)");
                continue;
            }

            // Check for circular dependencies
            if (hasCircularDependency(dungeon)) {
                errors.add("Dungeon '" + dungeon.getId() + "' has circular dependency in prerequisite chain");
            }
        }

        return errors;
    }

    /**
     * Check if a dungeon has a circular dependency
     *
     * @param dungeon the dungeon to check
     * @return true if circular dependency detected
     */
    private boolean hasCircularDependency(Dungeon dungeon) {
        Set<String> visited = new HashSet<>();
        Dungeon current = dungeon;

        while (current != null) {
            if (visited.contains(current.getId())) {
                return true; // Circular dependency found
            }

            visited.add(current.getId());

            String prerequisite = current.getPrerequisite();
            if (prerequisite == null || prerequisite.isEmpty()) {
                return false;
            }

            current = plugin.getDungeonManager().getDungeon(prerequisite);
        }

        return false;
    }

    /**
     * Get progression percentage for a player
     * Returns percentage of dungeons completed
     *
     * @param player the player to check
     * @return percentage (0-100)
     */
    public int getProgressionPercentage(Player player) {
        PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);
        int total = plugin.getDungeonManager().getAllDungeons().size();

        if (total == 0) {
            return 100;
        }

        int completed = progress.getCompletedDungeons().size();
        return (completed * 100) / total;
    }

    /**
     * Get formatted prerequisite message for a dungeon
     *
     * @param dungeon the dungeon
     * @return formatted message
     */
    public String getPrerequisiteMessage(Dungeon dungeon) {
        String prerequisite = dungeon.getPrerequisite();

        if (prerequisite == null || prerequisite.isEmpty()) {
            return "§a无前置要求";
        }

        Dungeon prereqDungeon = plugin.getDungeonManager().getDungeon(prerequisite);
        if (prereqDungeon != null) {
            return "§e前置地下城: §c" + prereqDungeon.getDisplayName();
        } else {
            return "§c前置地下城: " + prerequisite + " §7(未找到)";
        }
    }
}
