package com.example.dungeon.data.models;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Player progress data model
 * Stores player's dungeon completion records
 */
public class PlayerProgress {

    private static final List<String> GRADE_ORDER = Arrays.asList("S", "A", "B", "C");

    private UUID uuid;
    private String name;

    @SerializedName("completed_dungeons")
    private List<DungeonRecord> completedDungeons;

    @SerializedName("unlocked_dungeons")
    private List<String> unlockedDungeons;

    @SerializedName("last_fail_time")
    private Map<String, Long> lastFailTime;

    @SerializedName("pending_item_return")
    private List<SerializedItem> pendingItemReturn;

    public PlayerProgress(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
        this.completedDungeons = new ArrayList<>();
        this.unlockedDungeons = new ArrayList<>();
        this.lastFailTime = new HashMap<>();
        this.pendingItemReturn = new ArrayList<>();
    }

    /**
     * Check if player has completed a dungeon
     */
    public boolean hasCompleted(String dungeonId) {
        return completedDungeons.stream()
                .anyMatch(record -> record.getDungeonId().equals(dungeonId));
    }

    /**
     * Get dungeon record for a specific dungeon
     */
    public DungeonRecord getRecord(String dungeonId) {
        return completedDungeons.stream()
                .filter(record -> record.getDungeonId().equals(dungeonId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Get unclaimed grades from achieved grade down to C
     */
    public List<String> getUnclaimedGradesUpTo(String dungeonId, String achievedGrade) {
        List<String> result = new ArrayList<>();
        DungeonRecord record = getRecord(dungeonId);
        int achievedIndex = GRADE_ORDER.indexOf(achievedGrade);

        if (achievedIndex == -1) return result;

        for (int i = achievedIndex; i < GRADE_ORDER.size(); i++) {
            String grade = GRADE_ORDER.get(i);
            if (record == null || !record.hasClaimedGrade(grade)) {
                result.add(grade);
            }
        }
        return result;
    }

    /**
     * Mark grades as claimed for a dungeon
     */
    public void claimGrades(String dungeonId, List<String> grades) {
        DungeonRecord record = getRecord(dungeonId);
        if (record != null) {
            for (String grade : grades) {
                record.claimGrade(grade);
            }
        }
    }

    /**
     * Record a dungeon completion
     */
    public void recordCompletion(String dungeonId, int timeUsed, String grade) {
        DungeonRecord record = getRecord(dungeonId);
        if (record == null) {
            record = new DungeonRecord(dungeonId);
            record.setFirstClearTime(System.currentTimeMillis());
            completedDungeons.add(record);
        }

        record.incrementClears();
        if (record.getBestTime() == 0 || timeUsed < record.getBestTime()) {
            record.setBestTime(timeUsed);
            record.setBestGrade(grade);
        }
    }

    /**
     * Check if player has unlocked a dungeon
     */
    public boolean hasUnlocked(String dungeonId) {
        return unlockedDungeons.contains(dungeonId);
    }

    /**
     * Unlock a dungeon for this player
     */
    public void unlockDungeon(String dungeonId) {
        if (!unlockedDungeons.contains(dungeonId)) {
            unlockedDungeons.add(dungeonId);
        }
    }

    /**
     * Record a failure timestamp
     */
    public void recordFailure(String dungeonId) {
        lastFailTime.put(dungeonId, System.currentTimeMillis());
    }

    /**
     * Get remaining cooldown time in seconds
     */
    public long getRemainingCooldown(String dungeonId, int cooldownSeconds) {
        Long lastFail = lastFailTime.get(dungeonId);
        if (lastFail == null) {
            return 0;
        }
        long elapsed = (System.currentTimeMillis() - lastFail) / 1000;
        return Math.max(0, cooldownSeconds - elapsed);
    }

    // Getters and setters

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<DungeonRecord> getCompletedDungeons() {
        return completedDungeons;
    }

    public List<String> getUnlockedDungeons() {
        return unlockedDungeons;
    }

    public Map<String, Long> getLastFailTime() {
        return lastFailTime;
    }

    public List<SerializedItem> getPendingItemReturn() {
        return pendingItemReturn;
    }

    public void setPendingItemReturn(List<SerializedItem> pendingItemReturn) {
        this.pendingItemReturn = pendingItemReturn;
    }

    /**
     * Dungeon completion record
     */
    public static class DungeonRecord {
        @SerializedName("dungeon_id")
        private String dungeonId;

        @SerializedName("first_clear_time")
        private long firstClearTime;

        @SerializedName("best_time")
        private int bestTime;

        @SerializedName("best_grade")
        private String bestGrade;

        @SerializedName("total_clears")
        private int totalClears;

        @SerializedName("claimed_grades")
        private List<String> claimedGrades;

        public DungeonRecord(String dungeonId) {
            this.dungeonId = dungeonId;
            this.totalClears = 0;
        }

        public String getDungeonId() {
            return dungeonId;
        }

        public long getFirstClearTime() {
            return firstClearTime;
        }

        public void setFirstClearTime(long firstClearTime) {
            this.firstClearTime = firstClearTime;
        }

        public int getBestTime() {
            return bestTime;
        }

        public void setBestTime(int bestTime) {
            this.bestTime = bestTime;
        }

        public String getBestGrade() {
            return bestGrade;
        }

        public void setBestGrade(String bestGrade) {
            this.bestGrade = bestGrade;
        }

        public int getTotalClears() {
            return totalClears;
        }

        public void incrementClears() {
            this.totalClears++;
        }

        public boolean hasClaimedGrade(String grade) {
            return claimedGrades != null && claimedGrades.contains(grade);
        }

        public void claimGrade(String grade) {
            if (claimedGrades == null) {
                claimedGrades = new ArrayList<>();
            }
            if (!claimedGrades.contains(grade)) {
                claimedGrades.add(grade);
            }
        }

        public List<String> getClaimedGrades() {
            return claimedGrades != null ? claimedGrades : new ArrayList<>();
        }
    }

    /**
     * Serialized item for pending returns
     */
    public static class SerializedItem {
        private int slot;
        private String data;

        public SerializedItem(int slot, String data) {
            this.slot = slot;
            this.data = data;
        }

        public int getSlot() {
            return slot;
        }

        public String getData() {
            return data;
        }
    }
}
