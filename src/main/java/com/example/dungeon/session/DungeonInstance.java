package com.example.dungeon.session;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.Dungeon;
import com.example.dungeon.data.models.DungeonLayer;
import com.example.dungeon.data.models.MonsterConfig;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

import java.util.*;
import java.util.Iterator;

/**
 * Represents a dungeon instance for a player session
 * Manages the instance world and spawned entities
 */
public class DungeonInstance {

    private final String instanceWorldName;
    private final Dungeon dungeon;
    private final UUID ownerUuid;

    // Tracked monsters in this instance
    private final Set<UUID> spawnedMonsters;
    private int totalMonsterCount;
    private int killedMonsterCount;

    // Layer tracking
    private int currentLayer;
    private boolean layerCleared;

    // Instance state
    private InstanceState state;
    private long createdTime;

    public DungeonInstance(String instanceWorldName, Dungeon dungeon, UUID ownerUuid) {
        this.instanceWorldName = instanceWorldName;
        this.dungeon = dungeon;
        this.ownerUuid = ownerUuid;
        this.spawnedMonsters = new HashSet<>();
        this.totalMonsterCount = 0;
        this.killedMonsterCount = 0;
        this.currentLayer = 1;
        this.layerCleared = false;
        this.state = InstanceState.LOADING;
        this.createdTime = System.currentTimeMillis();
    }

    /**
     * Get the world for this instance
     */
    public World getWorld() {
        return org.bukkit.Bukkit.getWorld(instanceWorldName);
    }

    /**
     * Get spawn location for current layer
     */
    public Location getSpawnLocation() {
        World world = getWorld();
        if (world == null) {
            return null;
        }

        if (dungeon.isLayersEnabled()) {
            if (currentLayer == 1 && dungeon.getUpperLayer() != null) {
                return Dungeon.parseLocation(dungeon.getUpperLayer().getSpawnLocation(), world);
            } else if (currentLayer == 2 && dungeon.getLowerLayer() != null) {
                return Dungeon.parseLocation(dungeon.getLowerLayer().getSpawnLocation(), world);
            }
        }

        return dungeon.getSpawnLocationAsLocation(world);
    }

    /**
     * Get monster configs for current layer
     */
    public List<MonsterConfig> getCurrentLayerMonsters() {
        if (dungeon.isLayersEnabled()) {
            if (currentLayer == 1 && dungeon.getUpperLayer() != null) {
                return dungeon.getUpperLayer().getMonsters();
            } else if (currentLayer == 2 && dungeon.getLowerLayer() != null) {
                return dungeon.getLowerLayer().getMonsters();
            }
        }
        return dungeon.getMonsters();
    }

    /**
     * Calculate total monster count for current layer
     */
    public int calculateTotalMonsters() {
        int total = 0;
        for (MonsterConfig config : getCurrentLayerMonsters()) {
            total += config.getAmount();
        }
        return total;
    }

    /**
     * Register a spawned monster
     */
    public void registerMonster(LivingEntity entity) {
        spawnedMonsters.add(entity.getUniqueId());
        totalMonsterCount++;
    }

    /**
     * Mark a monster as killed
     */
    public boolean markMonsterKilled(UUID entityUuid) {
        if (spawnedMonsters.remove(entityUuid)) {
            killedMonsterCount++;
            return true;
        }
        return false;
    }

    /**
     * Check if entity is a tracked monster in this instance
     */
    public boolean isTrackedMonster(Entity entity) {
        return spawnedMonsters.contains(entity.getUniqueId());
    }

    /**
     * Clean up dead or invalid monsters from tracking set
     * @return number of monsters removed
     */
    public int cleanupDeadMonsters() {
        World world = getWorld();
        if (world == null) {
            return 0;
        }

        int removed = 0;
        Iterator<UUID> iterator = spawnedMonsters.iterator();
        while (iterator.hasNext()) {
            UUID monsterUuid = iterator.next();
            Entity entity = world.getEntity(monsterUuid);

            // Remove if entity doesn't exist, is dead, or is no longer valid
            if (entity == null || !entity.isValid() ||
                    (entity instanceof LivingEntity living && living.isDead())) {
                iterator.remove();
                killedMonsterCount++;
                removed++;
            }
        }
        return removed;
    }

    /**
     * Get remaining monster count (with live entity validation)
     */
    public int getRemainingMonsters() {
        cleanupDeadMonsters();
        return spawnedMonsters.size();
    }

    /**
     * Check if current layer is cleared (with live entity validation)
     */
    public boolean isCurrentLayerCleared() {
        cleanupDeadMonsters();
        return spawnedMonsters.isEmpty() && totalMonsterCount > 0;
    }

    /**
     * Check if there is a next layer
     */
    public boolean hasNextLayer() {
        if (!dungeon.isLayersEnabled()) {
            return false;
        }
        return currentLayer == 1 && dungeon.getLowerLayer() != null;
    }

    /**
     * Advance to next layer
     */
    public void advanceToNextLayer() {
        currentLayer++;
        totalMonsterCount = 0;
        killedMonsterCount = 0;
        spawnedMonsters.clear();
        layerCleared = false;
    }

    /**
     * Check if dungeon is fully cleared
     */
    public boolean isDungeonCleared() {
        if (isCurrentLayerCleared()) {
            if (hasNextLayer()) {
                return false;
            }
            return true;
        }
        return false;
    }

    /**
     * Clean up all spawned monsters
     */
    public void cleanup() {
        World world = getWorld();
        if (world == null) {
            return;
        }

        for (UUID monsterUuid : new HashSet<>(spawnedMonsters)) {
            for (LivingEntity entity : world.getLivingEntities()) {
                if (entity.getUniqueId().equals(monsterUuid)) {
                    entity.remove();
                    break;
                }
            }
        }
        spawnedMonsters.clear();
        state = InstanceState.CLEANUP;
    }

    // Getters and setters

    public String getInstanceWorldName() {
        return instanceWorldName;
    }

    public Dungeon getDungeon() {
        return dungeon;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public int getTotalMonsterCount() {
        return totalMonsterCount;
    }

    public int getKilledMonsterCount() {
        return killedMonsterCount;
    }

    public int getCurrentLayer() {
        return currentLayer;
    }

    public InstanceState getState() {
        return state;
    }

    public void setState(InstanceState state) {
        this.state = state;
    }

    public long getCreatedTime() {
        return createdTime;
    }

    public Set<UUID> getSpawnedMonsters() {
        return Collections.unmodifiableSet(spawnedMonsters);
    }

    /**
     * Instance state enum
     */
    public enum InstanceState {
        LOADING,    // Instance is being created
        READY,      // Instance is ready for play
        ACTIVE,     // Player is actively in the instance
        CLEANUP,    // Instance is being cleaned up
        DELETED     // Instance has been deleted
    }
}
