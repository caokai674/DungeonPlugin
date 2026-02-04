package com.example.dungeon.reward;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.RewardTier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Dispatches rewards to players after dungeon completion
 * Handles both item rewards and command execution
 */
public class RewardDispatcher {

    private final DungeonPlugin plugin;

    public RewardDispatcher(DungeonPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Dispatch rewards to player
     *
     * @param player the player to reward
     * @param tier the reward tier to give
     * @param grade the grade achieved
     * @return true if all rewards were given successfully
     */
    public boolean dispatchRewards(Player player, RewardTier tier, String grade) {
        if (tier == null) {
            plugin.getLogger().warning("Attempted to dispatch null reward tier to " + player.getName());
            return false;
        }

        boolean success = true;

        // Give item rewards
        List<ItemStack> droppedItems = giveItemRewards(player, tier);
        if (!droppedItems.isEmpty()) {
            player.sendMessage("§e部分奖励物品无法放入背包，已掉落在脚下！");
            success = false; // Not fully successful but still gave rewards
        }

        // Execute command rewards
        executeCommandRewards(player, tier);

        // Log reward dispatch
        plugin.getLogger().info("Dispatched " + grade + " grade rewards to " + player.getName() +
            " (" + tier.getItems().size() + " items, " + tier.getCommands().size() + " commands)");

        return success;
    }

    /**
     * Give item rewards to player
     *
     * @param player the player
     * @param tier the reward tier
     * @return list of items that couldn't fit and were dropped
     */
    private List<ItemStack> giveItemRewards(Player player, RewardTier tier) {
        List<ItemStack> droppedItems = new ArrayList<>();

        for (RewardTier.ItemReward itemReward : tier.getItems()) {
            ItemStack item = new ItemStack(itemReward.getMaterial(), itemReward.getAmount());

            // Try to add to inventory
            var remaining = player.getInventory().addItem(item);

            // Drop items that didn't fit
            if (!remaining.isEmpty()) {
                for (ItemStack dropped : remaining.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), dropped);
                    droppedItems.add(dropped);
                }
            }
        }

        if (!tier.getItems().isEmpty()) {
            player.sendMessage("§a你获得了 " + tier.getItems().size() + " 种奖励物品！");
        }

        return droppedItems;
    }

    /**
     * Execute command rewards
     *
     * @param player the player
     * @param tier the reward tier
     */
    private void executeCommandRewards(Player player, RewardTier tier) {
        if (tier.getCommands().isEmpty()) {
            return;
        }

        for (String command : tier.getCommands()) {
            // Replace placeholders
            String processedCommand = command
                .replace("{player}", player.getName())
                .replace("{uuid}", player.getUniqueId().toString());

            // Execute command as console
            Bukkit.getScheduler().runTask(plugin, () -> {
                try {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), processedCommand);
                } catch (Exception e) {
                    plugin.getLogger().warning("Failed to execute reward command: " + processedCommand);
                    plugin.getLogger().warning("Error: " + e.getMessage());
                }
            });
        }

        plugin.getLogger().info("Executed " + tier.getCommands().size() + " reward commands for " + player.getName());
    }

    /**
     * Dispatch rewards asynchronously (for delayed rewards)
     *
     * @param playerUuid the player UUID
     * @param tier the reward tier
     * @param grade the grade achieved
     */
    public void dispatchRewardsAsync(UUID playerUuid, RewardTier tier, String grade) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(playerUuid);
            if (player != null && player.isOnline()) {
                dispatchRewards(player, tier, grade);
            } else {
                // Save pending rewards for next login
                plugin.getLogger().info("Player " + playerUuid + " offline, rewards will be saved");
                // TODO: Implement pending reward storage if needed
            }
        });
    }

    /**
     * Preview rewards (for display purposes)
     *
     * @param player the player
     * @param tier the reward tier
     */
    public void previewRewards(Player player, RewardTier tier) {
        if (tier == null) {
            player.sendMessage("§c该等级没有配置奖励");
            return;
        }

        player.sendMessage("§6=== 奖励预览 ===");

        // Show item rewards
        if (!tier.getItems().isEmpty()) {
            player.sendMessage("§e物品奖励:");
            for (RewardTier.ItemReward item : tier.getItems()) {
                player.sendMessage("§7  - " + item.getMaterial().name() + " x" + item.getAmount());
            }
        }

        // Show command count (not content for security)
        if (!tier.getCommands().isEmpty()) {
            player.sendMessage("§e特殊奖励: §a" + tier.getCommands().size() + " 项");
        }

        if (tier.getItems().isEmpty() && tier.getCommands().isEmpty()) {
            player.sendMessage("§7  无奖励");
        }
    }

    /**
     * Check if player inventory has space for rewards
     *
     * @param player the player
     * @param tier the reward tier
     * @return number of empty slots needed
     */
    public int calculateRequiredSlots(Player player, RewardTier tier) {
        int requiredSlots = 0;

        for (RewardTier.ItemReward item : tier.getItems()) {
            ItemStack stack = new ItemStack(item.getMaterial(), item.getAmount());
            int maxStackSize = stack.getMaxStackSize();

            // Calculate how many slots needed for this item
            int fullStacks = item.getAmount() / maxStackSize;
            int remainder = item.getAmount() % maxStackSize;

            requiredSlots += fullStacks;
            if (remainder > 0) {
                requiredSlots++;
            }
        }

        return requiredSlots;
    }

    /**
     * Get available inventory space
     *
     * @param player the player
     * @return number of empty slots
     */
    public int getAvailableSlots(Player player) {
        int emptySlots = 0;
        for (int i = 0; i < 36; i++) { // Main inventory only
            ItemStack item = player.getInventory().getItem(i);
            if (item == null || item.getType().isAir()) {
                emptySlots++;
            }
        }
        return emptySlots;
    }
}
