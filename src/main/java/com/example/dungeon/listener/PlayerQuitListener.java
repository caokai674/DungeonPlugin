package com.example.dungeon.listener;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.session.PlayerSession;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Listener for player quit events
 * Handles cleanup when players disconnect
 */
public class PlayerQuitListener implements Listener {

    private final DungeonPlugin plugin;

    public PlayerQuitListener(DungeonPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        // Check if player has active session
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (session != null) {
            plugin.getLogger().info("Player " + player.getName() +
                    " disconnected during dungeon challenge. Cleaning up session...");

            // Force end session (will record failure and save inventory)
            plugin.getSessionManager().forceEndSession(player.getUniqueId());
        }

        // Save and unload player data
        plugin.getPlayerDataManager().unload(player.getUniqueId());
    }
}
