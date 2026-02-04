package com.example.dungeon.session;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.BuffConfig;
import com.example.dungeon.data.models.Dungeon;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Player session data for dungeon challenges
 */
public class PlayerSession {

    private final UUID playerUuid;
    private final String playerName;
    private final Dungeon dungeon;
    private final long startTime;

    private SessionState state;
    private String instanceWorldName;

    // Player original state
    private Location originalLocation;
    private GameMode originalGameMode;
    private Map<Integer, ItemStack> originalInventory;
    private int[] preparedSlots;
    private Map<Integer, ItemStack> preparedItems;

    // Challenge state
    private int currentLayer;
    private int monstersRemaining;
    private BuffConfig selectedBuff;
    private DungeonInstance dungeonInstance;

    // Timer
    private BukkitTask timerTask;
    private int timeRemaining;
    private long challengeStartTime;
    private final boolean firstClear;

    public PlayerSession(Player player, Dungeon dungeon) {
        this.playerUuid = player.getUniqueId();
        this.playerName = player.getName();
        this.dungeon = dungeon;
        this.startTime = System.currentTimeMillis();
        this.state = SessionState.LOADING;
        this.currentLayer = 1;
        this.originalInventory = new HashMap<>();
        this.preparedItems = new HashMap<>();
        // 缓存首次通关标志，避免过程中进度写入导致判定改变
        this.firstClear = !DungeonPlugin.getInstance()
                .getPlayerDataManager()
                .getProgress(player)
                .hasCompleted(dungeon.getId());
    }

    /**
     * Get the player if online
     */
    public Player getPlayer() {
        return Bukkit.getPlayer(playerUuid);
    }

    /**
     * Start the challenge timer
     */
    public void startTimer() {
        this.timeRemaining = dungeon.getTimeLimit();
        this.challengeStartTime = System.nanoTime();

        timerTask = Bukkit.getScheduler().runTaskTimer(DungeonPlugin.getInstance(), () -> {
            timeRemaining--;

            Player player = getPlayer();
            if (player == null) {
                stopTimer();
                return;
            }

            // Periodically check for dead monsters and update count
            if (dungeonInstance != null && state == SessionState.FIGHTING) {
                int actualRemaining = dungeonInstance.getRemainingMonsters();
                if (actualRemaining != monstersRemaining) {
                    monstersRemaining = actualRemaining;
                    // Check for layer/dungeon completion
                    if (dungeonInstance.isCurrentLayerCleared()) {
                        DungeonPlugin.getInstance().getKillTracker()
                                .checkLayerCompletion(player, this, dungeonInstance);
                    }
                }
            }

            // Send action bar with time remaining
            String timeStr = formatTime(timeRemaining);
            player.sendActionBar(net.kyori.adventure.text.Component.text(
                    "§e剩余时间: §c" + timeStr + " §7| §e怪物: §c" + monstersRemaining));

            // Time warnings
            if (timeRemaining == 60 || timeRemaining == 30 || timeRemaining == 10) {
                player.sendMessage(DungeonPlugin.getInstance().getMessageManager()
                        .getWithPrefix("timer.warning", "time", String.valueOf(timeRemaining)));
            }

            // Time up
            if (timeRemaining <= 0) {
                stopTimer();
                player.sendMessage(DungeonPlugin.getInstance().getMessageManager()
                        .getWithPrefix("timer.timeout"));
                DungeonPlugin.getInstance().getSessionManager().endSession(player, false);
            }
        }, 20L, 20L);
    }

    /**
     * Stop the timer
     */
    public void stopTimer() {
        if (timerTask != null) {
            timerTask.cancel();
            timerTask = null;
        }
    }

    /**
     * Get time used in seconds
     */
    public int getTimeUsed() {
        return dungeon.getTimeLimit() - timeRemaining;
    }

    /**
     * Calculate grade based on remaining time
     */
    public String calculateGrade() {
        if (timeRemaining >= getGradeThreshold("S")) {
            return "S";
        } else if (timeRemaining >= getGradeThreshold("A")) {
            return "A";
        } else if (timeRemaining >= getGradeThreshold("B")) {
            return "B";
        } else {
            return "C";
        }
    }

    private int getGradeThreshold(String grade) {
        // Get from dungeon rewards config
        var rewards = dungeon.getRewards();
        if (rewards != null) {
            var firstClear = rewards.get("first_clear");
            if (firstClear != null) {
                var tier = firstClear.get(grade);
                if (tier != null) {
                    return tier.getTimeThreshold();
                }
            }
        }
        // Default thresholds
        return switch (grade) {
            case "S" -> 240;
            case "A" -> 180;
            case "B" -> 120;
            default -> 0;
        };
    }

    /**
     * Format time as MM:SS
     */
    private String formatTime(int seconds) {
        int mins = seconds / 60;
        int secs = seconds % 60;
        return String.format("%02d:%02d", mins, secs);
    }

    /**
     * Decrement monster count
     */
    public void decrementMonsters() {
        monstersRemaining--;
    }

    /**
     * Check if current layer is cleared
     */
    public boolean isLayerCleared() {
        return monstersRemaining <= 0;
    }

    /**
     * Advance to next layer
     */
    public void advanceLayer() {
        currentLayer++;
    }

    /**
     * Check if this is a first clear
     */
    public boolean isFirstClear() {
        return firstClear;
    }

    // Getters and setters

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public Dungeon getDungeon() {
        return dungeon;
    }

    public long getStartTime() {
        return startTime;
    }

    public SessionState getState() {
        return state;
    }

    public void setState(SessionState state) {
        this.state = state;
    }

    public String getInstanceWorldName() {
        return instanceWorldName;
    }

    public void setInstanceWorldName(String instanceWorldName) {
        this.instanceWorldName = instanceWorldName;
    }

    public Location getOriginalLocation() {
        return originalLocation;
    }

    public void setOriginalLocation(Location originalLocation) {
        this.originalLocation = originalLocation;
    }

    public GameMode getOriginalGameMode() {
        return originalGameMode;
    }

    public void setOriginalGameMode(GameMode originalGameMode) {
        this.originalGameMode = originalGameMode;
    }

    public Map<Integer, ItemStack> getOriginalInventory() {
        return originalInventory;
    }

    public void setOriginalInventory(Map<Integer, ItemStack> originalInventory) {
        this.originalInventory = originalInventory;
    }

    public int[] getPreparedSlots() {
        return preparedSlots;
    }

    public void setPreparedSlots(int[] preparedSlots) {
        this.preparedSlots = preparedSlots;
    }

    public Map<Integer, ItemStack> getPreparedItems() {
        return preparedItems;
    }

    public void setPreparedItems(Map<Integer, ItemStack> preparedItems) {
        this.preparedItems = preparedItems;
    }

    public int getCurrentLayer() {
        return currentLayer;
    }

    public void setCurrentLayer(int currentLayer) {
        this.currentLayer = currentLayer;
    }

    public int getMonstersRemaining() {
        return monstersRemaining;
    }

    public void setMonstersRemaining(int monstersRemaining) {
        this.monstersRemaining = monstersRemaining;
    }

    public BuffConfig getSelectedBuff() {
        return selectedBuff;
    }

    public void setSelectedBuff(BuffConfig selectedBuff) {
        this.selectedBuff = selectedBuff;
    }

    public int getTimeRemaining() {
        return timeRemaining;
    }

    public void setTimeRemaining(int timeRemaining) {
        this.timeRemaining = timeRemaining;
    }

    public DungeonInstance getDungeonInstance() {
        return dungeonInstance;
    }

    public void setDungeonInstance(DungeonInstance dungeonInstance) {
        this.dungeonInstance = dungeonInstance;
    }
}
