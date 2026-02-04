package com.example.dungeon.prerequisite;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.Dungeon;
import com.example.dungeon.data.models.PlayerProgress;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * Progress tracker for player dungeon progression
 * Tracks completion, unlocks, and achievements
 */
public class ProgressTracker {

    private final DungeonPlugin plugin;

    public ProgressTracker(DungeonPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Record a dungeon completion for a player
     * Updates progress and unlocks next dungeons
     *
     * @param player the player
     * @param dungeonId the completed dungeon ID
     * @param timeUsed time used in seconds
     * @param grade grade achieved (S/A/B/C)
     */
    public void recordCompletion(Player player, String dungeonId, int timeUsed, String grade) {
        PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);

        // Record the completion
        progress.recordCompletion(dungeonId, timeUsed, grade);

        // Unlock next dungeons
        unlockNextDungeons(player, dungeonId);

        // Save progress
        plugin.getPlayerDataManager().saveProgress(player.getUniqueId());
    }

    /**
     * Unlock dungeons that have this dungeon as prerequisite
     *
     * @param player the player
     * @param completedDungeonId the completed dungeon ID
     */
    private void unlockNextDungeons(Player player, String completedDungeonId) {
        PrerequisiteChecker checker = plugin.getPrerequisiteChecker();
        List<Dungeon> unlockedDungeons = checker.getUnlockedDungeons(completedDungeonId);

        for (Dungeon dungeon : unlockedDungeons) {
            player.sendMessage("§a✓ 解锁新地下城: §e" + dungeon.getDisplayName());
            plugin.getLogger().info("Unlocked dungeon " + dungeon.getId() + " for player " + player.getName());
        }
    }

    /**
     * Get player completion statistics
     *
     * @param player the player
     * @return map of statistic name to value
     */
    public Map<String, Object> getStatistics(Player player) {
        PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);
        Map<String, Object> stats = new HashMap<>();

        // Total dungeons
        int totalDungeons = plugin.getDungeonManager().getAllDungeons().size();
        int completedDungeons = progress.getCompletedDungeons().size();

        stats.put("total_dungeons", totalDungeons);
        stats.put("completed_dungeons", completedDungeons);
        stats.put("completion_percentage", totalDungeons > 0 ? (completedDungeons * 100) / totalDungeons : 0);

        // Grade distribution
        Map<String, Integer> gradeCount = new HashMap<>();
        for (PlayerProgress.DungeonRecord record : progress.getCompletedDungeons()) {
            String grade = record.getBestGrade();
            gradeCount.put(grade, gradeCount.getOrDefault(grade, 0) + 1);
        }
        stats.put("grade_distribution", gradeCount);

        // Total clears
        int totalClears = 0;
        for (PlayerProgress.DungeonRecord record : progress.getCompletedDungeons()) {
            totalClears += record.getTotalClears();
        }
        stats.put("total_clears", totalClears);

        // Best time
        int bestTime = Integer.MAX_VALUE;
        String bestTimeDungeon = null;
        for (PlayerProgress.DungeonRecord record : progress.getCompletedDungeons()) {
            if (record.getBestTime() < bestTime && record.getBestTime() > 0) {
                bestTime = record.getBestTime();
                bestTimeDungeon = record.getDungeonId();
            }
        }
        if (bestTimeDungeon != null) {
            stats.put("best_time", bestTime);
            stats.put("best_time_dungeon", bestTimeDungeon);
        }

        return stats;
    }

    /**
     * Get leaderboard data for a dungeon
     *
     * @param dungeonId the dungeon ID
     * @param limit maximum number of entries
     * @return list of leaderboard entries
     */
    public List<LeaderboardEntry> getLeaderboard(String dungeonId, int limit) {
        List<LeaderboardEntry> entries = new ArrayList<>();

        // Get all player data
        for (UUID uuid : plugin.getPlayerDataManager().getAllPlayerUUIDs()) {
            PlayerProgress progress = plugin.getPlayerDataManager().getProgress(uuid, null);
            if (progress == null) {
                continue;
            }

            PlayerProgress.DungeonRecord record = progress.getRecord(dungeonId);
            if (record != null && record.getBestTime() > 0) {
                entries.add(new LeaderboardEntry(
                        progress.getName(),
                        record.getBestTime(),
                        record.getBestGrade(),
                        record.getTotalClears()
                ));
            }
        }

        // Sort by best time (ascending)
        entries.sort(Comparator.comparingInt(LeaderboardEntry::getBestTime));

        // Limit results
        if (entries.size() > limit) {
            entries = entries.subList(0, limit);
        }

        return entries;
    }

    /**
     * Check if player has achieved perfect completion (all S ranks)
     *
     * @param player the player
     * @return true if all completed dungeons have S rank
     */
    public boolean hasPerfectCompletion(Player player) {
        PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);

        // Must have completed at least one dungeon
        if (progress.getCompletedDungeons().isEmpty()) {
            return false;
        }

        // Check if all have S rank
        for (PlayerProgress.DungeonRecord record : progress.getCompletedDungeons()) {
            if (!"S".equals(record.getBestGrade())) {
                return false;
            }
        }

        return true;
    }

    /**
     * Get next recommended dungeon for player
     * Returns the first unlocked dungeon that hasn't been completed
     *
     * @param player the player
     * @return recommended dungeon, or null if all completed
     */
    public Dungeon getNextRecommendedDungeon(Player player) {
        PrerequisiteChecker checker = plugin.getPrerequisiteChecker();
        List<Dungeon> accessible = checker.getAccessibleDungeons(player);
        PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);

        // Find first accessible dungeon that hasn't been completed
        for (Dungeon dungeon : accessible) {
            if (!progress.hasCompleted(dungeon.getId())) {
                return dungeon;
            }
        }

        return null; // All accessible dungeons completed
    }

    /**
     * Leaderboard entry class
     */
    public static class LeaderboardEntry {
        private final String playerName;
        private final int bestTime;
        private final String bestGrade;
        private final int totalClears;

        public LeaderboardEntry(String playerName, int bestTime, String bestGrade, int totalClears) {
            this.playerName = playerName;
            this.bestTime = bestTime;
            this.bestGrade = bestGrade;
            this.totalClears = totalClears;
        }

        public String getPlayerName() {
            return playerName;
        }

        public int getBestTime() {
            return bestTime;
        }

        public String getBestGrade() {
            return bestGrade;
        }

        public int getTotalClears() {
            return totalClears;
        }
    }
}
