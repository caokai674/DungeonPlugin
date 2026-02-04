package com.example.dungeon.manager;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.Dungeon;
import com.example.dungeon.data.models.PlayerProgress;
import com.example.dungeon.data.models.RewardTier;
import com.example.dungeon.session.PlayerSession;
import com.example.dungeon.session.SessionState;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Session manager - handles player sessions in dungeons
 */
public class SessionManager {

    private final DungeonPlugin plugin;
    private final Map<UUID, PlayerSession> sessions;

    public SessionManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.sessions = new ConcurrentHashMap<>();
    }

    /**
     * Check if a player has an active session
     */
    public boolean hasSession(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    /**
     * Get a player's session
     */
    public PlayerSession getSession(Player player) {
        return sessions.get(player.getUniqueId());
    }

    /**
     * Get a player's session by UUID
     */
    public PlayerSession getSession(UUID uuid) {
        return sessions.get(uuid);
    }

    /**
     * Get a player's session by world name
     * Since dungeons are single-player instances, each world maps to exactly one player
     */
    public PlayerSession getSessionByWorld(String worldName) {
        for (PlayerSession session : sessions.values()) {
            if (worldName.equals(session.getInstanceWorldName())) {
                return session;
            }
        }
        return null;
    }

    /**
     * Start a new session for a player
     */
    public PlayerSession startSession(Player player, Dungeon dungeon, int[] slots) {
        // Check if player already has a session
        if (hasSession(player)) {
            return null;
        }

        // Create new session
        PlayerSession session = new PlayerSession(player, dungeon);
        session.setPreparedSlots(slots);
        session.setOriginalLocation(player.getLocation());
        session.setOriginalGameMode(player.getGameMode());

        sessions.put(player.getUniqueId(), session);

        return session;
    }

    /**
     * End a player's session
     */
    public void endSession(Player player, boolean success) {
        PlayerSession session = sessions.remove(player.getUniqueId());
        if (session == null) {
            return;
        }

        // Stop timer if running
        session.stopTimer();

        // Set result
        if (success) {
            session.setState(SessionState.COMPLETED);
        } else {
            session.setState(SessionState.FAILED);
        }

        // Restore player state
        restorePlayer(player, session);

        // Handle inventory and rewards
        if (success) {
            handleSuccess(player, session);
        } else {
            handleFailure(player, session);
        }

        // Delete instance world after delay
        if (session.getInstanceWorldName() != null) {
            String worldName = session.getInstanceWorldName();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                plugin.getWorldManager().deleteInstanceWorld(worldName);
            }, plugin.getConfigManager().getDeleteDelay() * 20L);
        }
    }

    /**
     * Handle successful dungeon completion
     */
    private void handleSuccess(Player player, PlayerSession session) {
        try {
            String grade = plugin.getRewardCalculator().calculateGrade(session);
            String dungeonId = session.getDungeon().getId();
            PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);

            // Restore inventory first
            plugin.getItemPrepareManager().restoreInventorySuccess(player, true);

            // Display completion info
            player.sendMessage("§6=== 挑战完成 ===");
            player.sendMessage("§e评级: " + plugin.getRewardCalculator().getGradeColor(grade) + grade);
            player.sendMessage("§e用时: §a" + plugin.getRewardCalculator().formatTime(session.getTimeUsed()));

            // Get unclaimed grades (from achieved grade down to C)
            List<String> unclaimedGrades = progress.getUnclaimedGradesUpTo(dungeonId, grade);

            if (!unclaimedGrades.isEmpty()) {
                // First-time rewards for unclaimed grades
                Map<String, RewardTier> firstClearTiers =
                    plugin.getRewardCalculator().getFirstClearRewardTiers(session, unclaimedGrades);

                for (Map.Entry<String, RewardTier> entry : firstClearTiers.entrySet()) {
                    String rewardGrade = entry.getKey();
                    RewardTier tier = entry.getValue();
                    player.sendMessage("§a首次达成 " + rewardGrade + " 级奖励:");
                    plugin.getRewardDispatcher().dispatchRewards(player, tier, rewardGrade);
                }

                // Mark grades as claimed
                progress.claimGrades(dungeonId, unclaimedGrades);
            } else {
                // All grades claimed - repeat clear reward only
                RewardTier repeatTier = plugin.getRewardCalculator().getRepeatClearRewardTier(session, grade);
                if (repeatTier != null) {
                    player.sendMessage("§e重复通关奖励:");
                    plugin.getRewardDispatcher().dispatchRewards(player, repeatTier, grade);
                }
            }

            // Record completion and save
            progress.recordCompletion(dungeonId, session.getTimeUsed(), grade);
            if (session.isFirstClear()) {
                unlockNextDungeon(player, dungeonId);
            }
            plugin.getPlayerDataManager().saveProgress(player.getUniqueId());
        } catch (Exception e) {
            plugin.getLogger().severe("Error handling success: " + e.getMessage());
            e.printStackTrace();
            player.sendMessage("§c发生错误！请联系管理员。");
        }
    }

    /**
     * Handle dungeon failure
     */
    private void handleFailure(Player player, PlayerSession session) {
        try {
            // Restore inventory (failure mode - returns prepared items)
            int droppedCount = plugin.getItemPrepareManager().restoreInventoryFailure(player);

            player.sendMessage("§c挑战失败！");
            player.sendMessage("§e你的物品已返还。");

            if (droppedCount > 0) {
                player.sendMessage("§e部分物品无法放入背包，已掉落在脚下！");
            }

            // Record failure for cooldown
            PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);
            if (progress != null) {
                progress.recordFailure(session.getDungeon().getId());
                plugin.getPlayerDataManager().saveProgress(player.getUniqueId());
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Error handling failure for " + player.getName() + ": " + e.getMessage());
            e.printStackTrace();
            player.sendMessage("§c发生错误！请联系管理员。");
        }
    }

    /**
     * Unlock the next dungeon in progression chain
     */
    private void unlockNextDungeon(Player player, String completedDungeonId) {
        // Find dungeons that have this dungeon as prerequisite
        for (Dungeon dungeon : plugin.getDungeonManager().getAllDungeons()) {
            if (completedDungeonId.equals(dungeon.getPrerequisite())) {
                player.sendMessage("§a解锁新地下城: §e" + dungeon.getDisplayName());
                plugin.getLogger().info("Unlocked dungeon " + dungeon.getId() + " for " + player.getName());
            }
        }
    }

    /**
     * Restore player to original state
     */
    private void restorePlayer(Player player, PlayerSession session) {
        try {
            // Restore game mode
            GameMode originalGameMode = session.getOriginalGameMode();
            if (originalGameMode != null) {
                player.setGameMode(originalGameMode);
            }

            // Clear buff effects using BuffManager
            plugin.getBuffManager().clearBuffs(player);

            // Teleport back to original location
            Location originalLoc = session.getOriginalLocation();
            if (originalLoc != null && originalLoc.getWorld() != null) {
                player.teleport(originalLoc);
            } else {
                // Fallback to main world spawn
                World mainWorld = Bukkit.getWorlds().get(0);
                if (mainWorld != null) {
                    player.teleport(mainWorld.getSpawnLocation());
                } else {
                    plugin.getLogger().warning("Could not find main world to teleport " + player.getName());
                }
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Error restoring player " + player.getName() + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Force end a session (for player quit, etc.)
     * Saves inventory snapshot for later restoration
     */
    public void forceEndSession(UUID uuid) {
        PlayerSession session = sessions.remove(uuid);
        if (session == null) {
            return;
        }

        session.stopTimer();
        session.setState(SessionState.FAILED);

        // Save inventory snapshot for later restoration (player is offline)
        plugin.getItemPrepareManager().forceCleanup(uuid);

        // Record failure in player data
        plugin.getPlayerDataManager().getProgress(uuid, session.getPlayerName())
                .recordFailure(session.getDungeon().getId());
        plugin.getPlayerDataManager().saveProgressSync(uuid);

        // Delete instance world
        if (session.getInstanceWorldName() != null) {
            plugin.getWorldManager().deleteInstanceWorld(session.getInstanceWorldName());
        }

        plugin.getLogger().info("Force ended session for " + uuid + ", inventory saved for restoration");
    }

    /**
     * Cleanup all active sessions
     */
    public void cleanupAllSessions() {
        for (UUID uuid : sessions.keySet()) {
            forceEndSession(uuid);
        }
    }

    /**
     * Get all active sessions
     */
    public Collection<PlayerSession> getAllSessions() {
        return sessions.values();
    }

    /**
     * Get session count
     */
    public int getSessionCount() {
        return sessions.size();
    }

    /**
     * Check if player is in a dungeon challenge
     */
    public boolean isInChallenge(Player player) {
        PlayerSession session = getSession(player);
        return session != null && session.getState() == SessionState.FIGHTING;
    }

    /**
     * Check if player is in buff selection phase
     */
    public boolean isSelectingBuff(Player player) {
        PlayerSession session = getSession(player);
        return session != null && session.getState() == SessionState.SELECTING;
    }
}
