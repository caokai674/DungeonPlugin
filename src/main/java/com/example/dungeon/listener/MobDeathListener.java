package com.example.dungeon.listener;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.combat.MobSpawner;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

/**
 * Listener for mob death events in dungeons
 * Delegates to KillTracker for actual tracking logic
 */
public class MobDeathListener implements Listener {

    private final DungeonPlugin plugin;

    public MobDeathListener(DungeonPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMobDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();

        // Check if this is a dungeon mob
        if (!entity.hasMetadata(MobSpawner.DUNGEON_MOB_KEY)) {
            return;
        }

        // Delegate to kill tracker (will find player by world since dungeons are single-player)
        boolean handled = plugin.getKillTracker().handleMonsterDeath(entity);

        if (handled && plugin.getConfigManager().isDebug()) {
            plugin.getLogger().info("Dungeon mob killed in world " + entity.getWorld().getName());
        }
    }
}
