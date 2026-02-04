package com.example.dungeon.teleport;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.Dungeon;
import com.example.dungeon.session.DungeonInstance;
import com.example.dungeon.session.PlayerSession;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Layer teleportation manager
 * Handles teleporting players between dungeon layers after clearing them
 */
public class LayerTeleporter {

    private final DungeonPlugin plugin;

    public LayerTeleporter(DungeonPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Teleport player to the next layer
     * This is called automatically when a layer is cleared
     *
     * @param player the player to teleport
     * @param session the player's session
     * @param instance the dungeon instance
     * @return true if teleport was successful, false otherwise
     */
    public boolean teleportToNextLayer(Player player, PlayerSession session, DungeonInstance instance) {
        if (!instance.hasNextLayer()) {
            plugin.getLogger().warning("Attempted to teleport to next layer when none exists");
            return false;
        }

        // Get next layer spawn location
        Location nextSpawn = getNextLayerSpawn(instance);
        if (nextSpawn == null) {
            plugin.getLogger().warning("Next layer spawn location is null for dungeon " + instance.getDungeon().getId());
            return false;
        }

        // Send layer transition message
        player.sendMessage(plugin.getMessageManager().getWithPrefix("combat.layer_cleared"));
        player.sendMessage(plugin.getMessageManager().get("combat.layer_transition",
                "from", String.valueOf(instance.getCurrentLayer()),
                "to", String.valueOf(instance.getCurrentLayer() + 1)));

        // Advance instance and session to next layer
        instance.advanceToNextLayer();
        session.advanceLayer();

        // Teleport with slight delay for effect
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            player.teleport(nextSpawn);
            player.sendMessage(plugin.getMessageManager().get("combat.layer_entered",
                    "layer", String.valueOf(instance.getCurrentLayer())));
        }, 20L); // 1 second delay

        return true;
    }

    /**
     * Get the spawn location for the next layer
     *
     * @param instance the dungeon instance
     * @return the spawn location, or null if not available
     */
    private Location getNextLayerSpawn(DungeonInstance instance) {
        Dungeon dungeon = instance.getDungeon();
        if (!dungeon.isLayersEnabled()) {
            return null;
        }

        // Next layer is always layer 2 (lower) since we only support 2 layers
        if (instance.getCurrentLayer() == 1 && dungeon.getLowerLayer() != null) {
            return Dungeon.parseLocation(
                    dungeon.getLowerLayer().getSpawnLocation(),
                    instance.getWorld()
            );
        }

        return null;
    }

    /**
     * Check if a dungeon has multiple layers
     *
     * @param dungeon the dungeon to check
     * @return true if the dungeon has multiple layers
     */
    public boolean hasMultipleLayers(Dungeon dungeon) {
        return dungeon.isLayersEnabled() &&
               dungeon.getUpperLayer() != null &&
               dungeon.getLowerLayer() != null;
    }

    /**
     * Get the total number of layers in a dungeon
     *
     * @param dungeon the dungeon
     * @return the number of layers (1 or 2)
     */
    public int getLayerCount(Dungeon dungeon) {
        if (!dungeon.isLayersEnabled()) {
            return 1;
        }

        int count = 0;
        if (dungeon.getUpperLayer() != null) {
            count++;
        }
        if (dungeon.getLowerLayer() != null) {
            count++;
        }

        return Math.max(1, count);
    }

    /**
     * Prepare the player for layer transition
     * Clears temporary effects and prepares UI
     *
     * @param player the player
     */
    public void prepareLayerTransition(Player player) {
        // Clear action bar
        player.sendActionBar(net.kyori.adventure.text.Component.empty());

        // Small health/food restoration between layers (optional)
        if (plugin.getConfigManager().isLayerRestoration()) {
            double currentHealth = player.getHealth();
            double maxHealth = player.getMaxHealth();
            double restorationAmount = maxHealth * 0.3; // Restore 30% of max health

            player.setHealth(Math.min(maxHealth, currentHealth + restorationAmount));
        }
    }

    /**
     * Get formatted layer name for display
     *
     * @param layer the layer number (1-based)
     * @return formatted layer name
     */
    public String getLayerDisplayName(int layer) {
        return switch (layer) {
            case 1 -> "§e上层 (Upper Layer)";
            case 2 -> "§c下层 (Lower Layer)";
            default -> "§7Layer " + layer;
        };
    }

    /**
     * Calculate completion percentage for current layer
     *
     * @param instance the dungeon instance
     * @return percentage (0-100)
     */
    public int calculateLayerProgress(DungeonInstance instance) {
        int total = instance.getTotalMonsterCount();
        if (total == 0) {
            return 0;
        }
        int killed = instance.getKilledMonsterCount();
        return (killed * 100) / total;
    }
}
