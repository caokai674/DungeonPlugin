package com.example.dungeon.combat;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.session.PlayerSession;
import com.example.dungeon.session.SessionState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages countdown timers for dungeon challenges
 * Handles time warnings, timeout, and ActionBar display
 */
public class TimerTask {

    private final DungeonPlugin plugin;

    // Active timers by player UUID
    private final Map<UUID, DungeonTimer> activeTimers;

    public TimerTask(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.activeTimers = new ConcurrentHashMap<>();
    }

    /**
     * Start a timer for a player session
     */
    public void startTimer(Player player, PlayerSession session) {
        UUID playerId = player.getUniqueId();

        // Cancel existing timer if any
        stopTimer(playerId);

        int timeLimit = session.getDungeon().getTimeLimit();
        DungeonTimer timer = new DungeonTimer(player, session, timeLimit);
        timer.start();

        activeTimers.put(playerId, timer);
    }

    /**
     * Stop a player's timer
     */
    public void stopTimer(UUID playerId) {
        DungeonTimer timer = activeTimers.remove(playerId);
        if (timer != null) {
            timer.cancel();
        }
    }

    /**
     * Stop a player's timer
     */
    public void stopTimer(Player player) {
        stopTimer(player.getUniqueId());
    }

    /**
     * Get remaining time for a player
     */
    public int getRemainingTime(UUID playerId) {
        DungeonTimer timer = activeTimers.get(playerId);
        return timer != null ? timer.getTimeRemaining() : 0;
    }

    /**
     * Check if a player has an active timer
     */
    public boolean hasActiveTimer(UUID playerId) {
        return activeTimers.containsKey(playerId);
    }

    /**
     * Cancel all active timers
     */
    public void cancelAllTimers() {
        for (DungeonTimer timer : activeTimers.values()) {
            timer.cancel();
        }
        activeTimers.clear();
    }

    /**
     * Internal timer class
     */
    private class DungeonTimer extends BukkitRunnable {

        private final Player player;
        private final PlayerSession session;
        private int timeRemaining;
        private boolean running;
        private BukkitTask task;

        public DungeonTimer(Player player, PlayerSession session, int timeLimit) {
            this.player = player;
            this.session = session;
            this.timeRemaining = timeLimit;
            this.running = false;
        }

        public void start() {
            this.running = true;
            session.setTimeRemaining(timeRemaining); // Sync initial value
            this.task = this.runTaskTimer(plugin, 0L, 20L); // Run every second
        }

        @Override
        public void run() {
            if (!running) {
                cancel();
                return;
            }

            // Check if player is still online
            if (!player.isOnline()) {
                handlePlayerOffline();
                return;
            }

            // Check if session is still valid
            if (session.getState() != SessionState.FIGHTING) {
                running = false;
                return;
            }

            // Periodically check for dead monsters and update count
            var dungeonInstance = session.getDungeonInstance();
            if (dungeonInstance != null) {
                int actualRemaining = dungeonInstance.getRemainingMonsters();
                if (actualRemaining != session.getMonstersRemaining()) {
                    session.setMonstersRemaining(actualRemaining);
                    // Check for layer/dungeon completion
                    if (dungeonInstance.isCurrentLayerCleared()) {
                        plugin.getKillTracker().checkLayerCompletion(player, session, dungeonInstance);
                        return; // Stop timer processing if layer cleared
                    }
                }
            }

            // Update ActionBar
            updateActionBar();

            // Time warnings
            handleTimeWarnings();

            // Check for timeout
            if (timeRemaining <= 0) {
                handleTimeout();
                return;
            }

            timeRemaining--;
            session.setTimeRemaining(timeRemaining);
        }

        /**
         * Update the ActionBar display
         */
        private void updateActionBar() {
            String timeStr = formatTime(timeRemaining);
            int monstersLeft = session.getMonstersRemaining();

            String color = getTimeColor();
            String message = color + "剩余时间: §c" + timeStr +
                    " §7| §e怪物: §c" + monstersLeft;

            player.sendActionBar(Component.text(
                    plugin.getMessageManager().colorize(message)));
        }

        /**
         * Get color based on remaining time
         */
        private String getTimeColor() {
            int timeLimit = session.getDungeon().getTimeLimit();
            double ratio = (double) timeRemaining / timeLimit;

            if (ratio > 0.5) {
                return "§a"; // Green - plenty of time
            } else if (ratio > 0.25) {
                return "§e"; // Yellow - getting low
            } else if (ratio > 0.1) {
                return "§6"; // Orange - running out
            } else {
                return "§c"; // Red - critical
            }
        }

        /**
         * Handle time warnings at specific thresholds
         */
        private void handleTimeWarnings() {
            switch (timeRemaining) {
                case 60 -> sendTimeWarning(60, "§e");
                case 30 -> sendTimeWarning(30, "§6");
                case 10 -> sendTimeWarning(10, "§c");
                case 5, 4, 3, 2, 1 -> sendFinalCountdown(timeRemaining);
            }
        }

        /**
         * Send a time warning message
         */
        private void sendTimeWarning(int seconds, String color) {
            player.sendMessage(plugin.getMessageManager()
                    .getWithPrefix("timer.warning", "time", String.valueOf(seconds)));

            // Show title for major warnings
            if (seconds >= 30) {
                showWarningTitle(color + seconds + "秒", "§7剩余时间");
            }
        }

        /**
         * Send final countdown with sound and title
         */
        private void sendFinalCountdown(int seconds) {
            player.sendMessage(plugin.getMessageManager()
                    .getWithPrefix("timer.countdown", "time", String.valueOf(seconds)));

            // Show title
            showWarningTitle("§c" + seconds, "");

            // Play sound
            player.playSound(player.getLocation(),
                    org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING,
                    1.0f,
                    1.5f - (seconds * 0.1f)); // Higher pitch as time decreases
        }

        /**
         * Show a warning title
         */
        private void showWarningTitle(String title, String subtitle) {
            player.showTitle(Title.title(
                    Component.text(plugin.getMessageManager().colorize(title)),
                    Component.text(plugin.getMessageManager().colorize(subtitle)),
                    Title.Times.times(
                            Duration.ofMillis(100),
                            Duration.ofMillis(500),
                            Duration.ofMillis(100)
                    )
            ));
        }

        /**
         * Handle timeout
         */
        private void handleTimeout() {
            running = false;

            player.sendMessage(plugin.getMessageManager().getWithPrefix("timer.timeout"));

            // Show timeout title
            player.showTitle(Title.title(
                    Component.text(plugin.getMessageManager().colorize("§c时间到！")),
                    Component.text(plugin.getMessageManager().colorize("§7挑战失败")),
                    Title.Times.times(
                            Duration.ofMillis(100),
                            Duration.ofSeconds(2),
                            Duration.ofMillis(500)
                    )
            ));

            // Play failure sound
            player.playSound(player.getLocation(),
                    org.bukkit.Sound.ENTITY_WITHER_DEATH,
                    0.5f,
                    0.5f);

            // End session as failed
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                plugin.getSessionManager().endSession(player, false);

                // Record failure for cooldown
                plugin.getPlayerDataManager().getProgress(player)
                        .recordFailure(session.getDungeon().getId());
                plugin.getPlayerDataManager().saveProgress(player.getUniqueId());
            }, 40L); // 2 second delay

            // Remove from active timers
            activeTimers.remove(player.getUniqueId());
        }

        /**
         * Handle player going offline
         */
        private void handlePlayerOffline() {
            running = false;

            // Force end session
            plugin.getSessionManager().forceEndSession(player.getUniqueId());

            // Record failure
            plugin.getPlayerDataManager().getProgress(player.getUniqueId(), player.getName())
                    .recordFailure(session.getDungeon().getId());
            plugin.getPlayerDataManager().saveProgress(player.getUniqueId());

            // Remove from active timers
            activeTimers.remove(player.getUniqueId());
        }

        /**
         * Format time as MM:SS
         */
        private String formatTime(int seconds) {
            int mins = seconds / 60;
            int secs = seconds % 60;
            return String.format("%02d:%02d", mins, secs);
        }

        public int getTimeRemaining() {
            return timeRemaining;
        }

        @Override
        public void cancel() {
            running = false;
            if (task != null && !task.isCancelled()) {
                task.cancel();
            }
        }
    }
}
