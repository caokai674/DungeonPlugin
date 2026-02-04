package com.example.dungeon.listener;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.session.PlayerSession;
import com.example.dungeon.session.SessionState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Listener for player death events in dungeons
 */
public class PlayerDeathListener implements Listener {

    private final DungeonPlugin plugin;

    public PlayerDeathListener(DungeonPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        PlayerSession session = plugin.getSessionManager().getSession(player);

        if (session == null || session.getState() != SessionState.FIGHTING) {
            return;
        }

        String deathMode = plugin.getConfigManager().getDeathMode();

        switch (deathMode.toUpperCase()) {
            case "FAIL" -> handleFailMode(event, player, session);
            case "RESPAWN" -> handleRespawnMode(event, player, session);
            case "SPECTATOR" -> handleSpectatorMode(event, player, session);
        }
    }

    /**
     * Handle FAIL mode - end challenge on death
     */
    private void handleFailMode(PlayerDeathEvent event, Player player, PlayerSession session) {
        // Clear drops and keep experience
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepLevel(true);

        // Mark as failed
        session.setState(SessionState.FAILED);

        // Send message
        player.sendMessage(plugin.getMessageManager().getWithPrefix("death.failed"));

        // Schedule teleport after respawn
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            // Force respawn if still dead
            if (player.isDead()) {
                player.spigot().respawn();
            }

            // End session
            plugin.getSessionManager().endSession(player, false);

            // Record failure
            plugin.getPlayerDataManager().getProgress(player)
                    .recordFailure(session.getDungeon().getId());
            plugin.getPlayerDataManager().saveProgress(player.getUniqueId());

            player.sendMessage(plugin.getMessageManager().getWithPrefix("inventory.items_returned"));
        }, 40L);  // 2 seconds delay
    }

    /**
     * Handle RESPAWN mode - respawn in place and continue
     */
    private void handleRespawnMode(PlayerDeathEvent event, Player player, PlayerSession session) {
        // Keep inventory if configured
        if (plugin.getConfigManager().isKeepInventory()) {
            event.setKeepInventory(true);
            event.getDrops().clear();
        }

        event.setKeepLevel(true);
        event.setDroppedExp(0);

        player.sendMessage(plugin.getMessageManager().getWithPrefix("death.respawning"));

        // Respawn at dungeon spawn
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isDead()) {
                player.spigot().respawn();
            }

            // Teleport to dungeon spawn
            var dungeon = session.getDungeon();
            var world = plugin.getWorldManager().getWorld(session.getInstanceWorldName());
            if (world != null) {
                player.teleport(dungeon.getSpawnLocationAsLocation(world));
            }
        }, 20L);
    }

    /**
     * Handle SPECTATOR mode - become spectator and watch
     */
    private void handleSpectatorMode(PlayerDeathEvent event, Player player, PlayerSession session) {
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepLevel(true);

        session.setState(SessionState.FAILED);

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isDead()) {
                player.spigot().respawn();
            }

            player.setGameMode(org.bukkit.GameMode.SPECTATOR);
            player.sendMessage(plugin.getMessageManager()
                    .getWithPrefix("death.failed"));
            player.sendMessage(plugin.getMessageManager().colorize(
                    "&7使用 /dungeon leave 退出观战"));
        }, 20L);
    }
}
