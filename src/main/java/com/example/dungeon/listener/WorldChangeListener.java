package com.example.dungeon.listener;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.session.PlayerSession;
import com.example.dungeon.session.SessionState;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Listener for world change events
 * Handles game mode changes when entering/leaving dungeons
 */
public class WorldChangeListener implements Listener {

    private final DungeonPlugin plugin;

    public WorldChangeListener(DungeonPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        String fromWorld = event.getFrom().getName();
        String toWorld = player.getWorld().getName();

        // Check if leaving dungeon world
        if (plugin.getWorldManager().isDungeonWorld(fromWorld) &&
                !plugin.getWorldManager().isDungeonWorld(toWorld)) {

            PlayerSession session = plugin.getSessionManager().getSession(player);
            if (session != null) {
                // Player left dungeon world while in session
                handleLeaveDungeon(player, session);
            }
        }

        // Check if entering dungeon template world (admin)
        if (plugin.getWorldManager().isTemplateWorld(toWorld) &&
                player.hasPermission("dungeon.manage")) {
            // Allow creative mode for building
            player.setGameMode(GameMode.CREATIVE);
        }
    }

    /**
     * Handle player leaving dungeon
     */
    private void handleLeaveDungeon(Player player, PlayerSession session) {
        // If session is still active, treat as failure
        if (session.getState() == SessionState.FIGHTING ||
                session.getState() == SessionState.SELECTING) {

            plugin.getSessionManager().endSession(player, false);

            // Record failure
            plugin.getPlayerDataManager().getProgress(player)
                    .recordFailure(session.getDungeon().getId());
            plugin.getPlayerDataManager().saveProgress(player.getUniqueId());

            player.sendMessage(plugin.getMessageManager()
                    .getWithPrefix("session.left"));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        PlayerSession session = plugin.getSessionManager().getSession(player);

        if (session == null) {
            return;
        }

        // Prevent teleporting out of dungeon while in challenge
        if (session.getState() == SessionState.FIGHTING) {
            String toWorld = event.getTo().getWorld().getName();

            // Allow teleport within dungeon instance
            if (session.getInstanceWorldName() != null &&
                    session.getInstanceWorldName().equals(toWorld)) {
                return;
            }

            // Block teleport to other worlds
            if (!plugin.getWorldManager().isDungeonWorld(toWorld)) {
                // Only block if not initiated by the plugin
                if (event.getCause() != PlayerTeleportEvent.TeleportCause.PLUGIN) {
                    event.setCancelled(true);
                    player.sendMessage(plugin.getMessageManager()
                            .getWithPrefix("session.already_in"));
                }
            }
        }
    }
}
