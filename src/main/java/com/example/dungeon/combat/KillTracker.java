package com.example.dungeon.combat;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.session.DungeonInstance;
import com.example.dungeon.session.PlayerSession;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks monster kills in dungeon instances
 * Determines layer/dungeon completion
 */
public class KillTracker {

    private final DungeonPlugin plugin;

    // Track instances by world name
    private final Map<String, DungeonInstance> instances;

    public KillTracker(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.instances = new ConcurrentHashMap<>();
    }

    /**
     * Register a dungeon instance for tracking
     */
    public void registerInstance(DungeonInstance instance) {
        instances.put(instance.getInstanceWorldName(), instance);
    }

    /**
     * Unregister a dungeon instance
     */
    public void unregisterInstance(String instanceWorldName) {
        instances.remove(instanceWorldName);
    }

    /**
     * Get instance by world name
     */
    public DungeonInstance getInstance(String worldName) {
        return instances.get(worldName);
    }

    /**
     * Handle a monster death event
     * @return true if this was a tracked dungeon monster
     */
    public boolean handleMonsterDeath(LivingEntity entity) {
        // Check if this is a dungeon mob
        if (!entity.hasMetadata(MobSpawner.DUNGEON_MOB_KEY)) {
            return false;
        }

        String worldName = entity.getWorld().getName();
        DungeonInstance instance = instances.get(worldName);

        if (instance == null) {
            return false;
        }

        // Find player by world since dungeons are single-player
        PlayerSession session = plugin.getSessionManager().getSessionByWorld(worldName);
        if (session == null) {
            return false;
        }

        Player killer = session.getPlayer();

        // Check if this specific monster is tracked
        if (!instance.isTrackedMonster(entity)) {
            return false;
        }

        // Mark monster as killed
        boolean killed = instance.markMonsterKilled(entity.getUniqueId());
        if (!killed) {
            return false;
        }

        // Update session monster count
        session.setMonstersRemaining(instance.getRemainingMonsters());

        // Notify player of remaining monsters
        int remaining = instance.getRemainingMonsters();
        if (remaining > 0) {
            killer.sendMessage(plugin.getMessageManager()
                    .getWithPrefix("combat.monsters_remaining", "count", String.valueOf(remaining)));
        }

        // Check for layer/dungeon completion
        if (instance.isCurrentLayerCleared()) {
            handleLayerCleared(killer, session, instance);
        }

        return true;
    }

    /**
     * Check layer completion (called from timer task)
     * Public method for periodic monster status check
     */
    public void checkLayerCompletion(Player player, PlayerSession session, DungeonInstance instance) {
        if (instance.isCurrentLayerCleared()) {
            handleLayerCleared(player, session, instance);
        }
    }

    /**
     * Handle layer cleared event
     */
    private void handleLayerCleared(Player player, PlayerSession session, DungeonInstance instance) {
        if (instance.hasNextLayer()) {
            // Advance to next layer
            handleNextLayer(player, session, instance);
        } else {
            // Dungeon complete!
            handleDungeonComplete(player, session, instance);
        }
    }

    /**
     * Handle transition to next layer
     */
    private void handleNextLayer(Player player, PlayerSession session, DungeonInstance instance) {
        // Use LayerTeleporter for layer transition
        plugin.getLayerTeleporter().prepareLayerTransition(player);

        boolean teleported = plugin.getLayerTeleporter().teleportToNextLayer(player, session, instance);

        if (!teleported) {
            plugin.getLogger().warning("Failed to teleport player " + player.getName() + " to next layer");
            return;
        }

        // Small delay before spawning next layer monsters
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
            // Spawn next layer monsters
            int spawned = plugin.getMobSpawner().spawnMonstersForLayer(instance);
            session.setMonstersRemaining(spawned);

            player.sendMessage(plugin.getMessageManager()
                    .getWithPrefix("combat.monsters_spawned", "count", String.valueOf(spawned)));
        }, 40L); // 2 second delay
    }

    /**
     * Handle dungeon completion
     * Note: Only sends completion message and triggers endSession.
     * Actual rewards/progress handling is done by SessionManager.handleSuccess()
     */
    private void handleDungeonComplete(Player player, PlayerSession session, DungeonInstance instance) {
        // Send basic completion message (detailed results shown by SessionManager)
        player.sendMessage(plugin.getMessageManager().get("combat.all_cleared"));

        // Unregister instance first (before endSession cleans up)
        unregisterInstance(instance.getInstanceWorldName());

        // End session successfully - SessionManager handles:
        // - Stop timer, restore player, calculate grade
        // - Record completion, unlock next dungeon, save progress
        // - Dispatch rewards
        plugin.getSessionManager().endSession(player, true);
    }



    /**
     * Get total tracked instances count
     */
    public int getInstanceCount() {
        return instances.size();
    }

    /**
     * Clean up all instances
     */
    public void cleanupAll() {
        for (DungeonInstance instance : instances.values()) {
            instance.cleanup();
        }
        instances.clear();
    }
}
