package com.example.dungeon.listener;

import com.example.dungeon.DungeonPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Listener for player join events
 * Handles restoration of pending items from previous failed dungeon runs
 */
public class PlayerJoinListener implements Listener {

    private final DungeonPlugin plugin;

    public PlayerJoinListener(DungeonPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        // Delay restoration by 1 tick to ensure player is fully loaded
        new BukkitRunnable() {
            @Override
            public void run() {
                try {
                    // Check and restore pending inventory from previous failed dungeon
                    if (plugin.getItemPrepareManager().hasPendingRestoration(player)) {
                        plugin.getLogger().info("Player " + player.getName() +
                                " has pending inventory restoration from previous dungeon failure");

                        boolean restored = plugin.getItemPrepareManager().restorePendingInventory(player);

                        if (restored) {
                            player.sendMessage(plugin.getMessageManager().getWithPrefix(
                                    "inventory.restored_on_login"));
                            plugin.getLogger().info("Successfully restored inventory for " + player.getName());
                        } else {
                            plugin.getLogger().warning("Failed to restore inventory for " + player.getName());
                        }
                    }
                } catch (Exception e) {
                    plugin.getLogger().severe("Error during join restoration for " + player.getName() + ": " + e.getMessage());
                    e.printStackTrace();
                    player.sendMessage("§c发生错误！如果物品丢失，请联系管理员。");
                }
            }
        }.runTaskLater(plugin, 1L);
    }
}
