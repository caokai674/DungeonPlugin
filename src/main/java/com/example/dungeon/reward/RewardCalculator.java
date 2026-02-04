package com.example.dungeon.reward;

import com.example.dungeon.data.models.Dungeon;
import com.example.dungeon.data.models.RewardTier;
import com.example.dungeon.session.PlayerSession;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Calculates rewards based on dungeon completion time and grade
 */
public class RewardCalculator {

    /**
     * Calculate reward grade based on remaining time
     * Grades: S, A, B, C (from best to worst)
     *
     * @param session the player session
     * @return grade string (S/A/B/C)
     */
    public String calculateGrade(PlayerSession session) {
        int timeRemaining = session.getTimeRemaining();
        Dungeon dungeon = session.getDungeon();

        // Get thresholds from dungeon config
        Map<String, Map<String, RewardTier>> rewards = dungeon.getRewards();
        if (rewards == null || rewards.isEmpty()) {
            return "C"; // Default grade if no rewards configured
        }

        // Try first_clear thresholds first, fallback to repeat_clear
        Map<String, RewardTier> tierMap = rewards.get("first_clear");
        if (tierMap == null) {
            tierMap = rewards.get("repeat_clear");
        }

        if (tierMap == null) {
            return "C";
        }

        // Check grades in order S -> A -> B -> C
        String[] grades = {"S", "A", "B", "C"};
        for (String grade : grades) {
            RewardTier tier = tierMap.get(grade);
            if (tier != null && timeRemaining >= tier.getTimeThreshold()) {
                return grade;
            }
        }

        return "C"; // Fallback
    }

    /**
     * Get the appropriate reward tier for a session
     *
     * @param session the player session
     * @param grade the calculated grade
     * @return the reward tier, or null if none configured
     */
    public RewardTier getRewardTier(PlayerSession session, String grade) {
        Dungeon dungeon = session.getDungeon();
        boolean isFirstClear = session.isFirstClear();

        Map<String, Map<String, RewardTier>> rewards = dungeon.getRewards();
        if (rewards == null) {
            return null;
        }

        // Get appropriate tier map (first_clear or repeat_clear)
        String clearType = isFirstClear ? "first_clear" : "repeat_clear";
        Map<String, RewardTier> tierMap = rewards.get(clearType);

        if (tierMap == null) {
            // Fallback to other clear type
            clearType = isFirstClear ? "repeat_clear" : "first_clear";
            tierMap = rewards.get(clearType);
        }

        if (tierMap == null) {
            return null;
        }

        return tierMap.get(grade);
    }

    /**
     * Calculate completion percentage (for display)
     *
     * @param timeUsed time used in seconds
     * @param timeLimit total time limit in seconds
     * @return percentage (0-100)
     */
    public int calculateCompletionPercentage(int timeUsed, int timeLimit) {
        if (timeLimit <= 0) {
            return 100;
        }
        return Math.min(100, (timeUsed * 100) / timeLimit);
    }

    /**
     * Get grade display color
     *
     * @param grade the grade (S/A/B/C)
     * @return color code string
     */
    public String getGradeColor(String grade) {
        return switch (grade.toUpperCase()) {
            case "S" -> "§6"; // Gold
            case "A" -> "§a"; // Green
            case "B" -> "§e"; // Yellow
            case "C" -> "§7"; // Gray
            default -> "§f"; // White
        };
    }

    /**
     * Format time as MM:SS
     *
     * @param seconds time in seconds
     * @return formatted string
     */
    public String formatTime(int seconds) {
        int mins = seconds / 60;
        int secs = seconds % 60;
        return String.format("%02d:%02d", mins, secs);
    }

    /**
     * Get performance rating description
     *
     * @param grade the grade
     * @return description string
     */
    public String getPerformanceDescription(String grade) {
        return switch (grade.toUpperCase()) {
            case "S" -> "完美通关";
            case "A" -> "优秀表现";
            case "B" -> "良好表现";
            case "C" -> "勉强通过";
            default -> "已完成";
        };
    }

    /**
     * Get first clear reward tiers for unclaimed grades
     */
    public Map<String, RewardTier> getFirstClearRewardTiers(
            PlayerSession session, List<String> unclaimedGrades) {
        Map<String, RewardTier> result = new LinkedHashMap<>();
        Dungeon dungeon = session.getDungeon();
        Map<String, Map<String, RewardTier>> rewards = dungeon.getRewards();

        if (rewards == null) return result;

        Map<String, RewardTier> firstClearTiers = rewards.get("first_clear");
        if (firstClearTiers == null) return result;

        for (String grade : unclaimedGrades) {
            RewardTier tier = firstClearTiers.get(grade);
            if (tier != null) {
                result.put(grade, tier);
            }
        }
        return result;
    }

    /**
     * Get repeat clear reward tier for a grade
     */
    public RewardTier getRepeatClearRewardTier(PlayerSession session, String grade) {
        Dungeon dungeon = session.getDungeon();
        Map<String, Map<String, RewardTier>> rewards = dungeon.getRewards();
        if (rewards == null) return null;

        Map<String, RewardTier> repeatTiers = rewards.get("repeat_clear");
        return repeatTiers != null ? repeatTiers.get(grade) : null;
    }
}
