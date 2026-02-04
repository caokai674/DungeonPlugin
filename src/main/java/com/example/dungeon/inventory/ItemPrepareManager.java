package com.example.dungeon.inventory;

import com.example.dungeon.DungeonPlugin;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * Manages player inventory preparation for dungeon challenges
 * Handles inventory isolation and item return on failure
 */
public class ItemPrepareManager {

    private final DungeonPlugin plugin;
    private final Map<UUID, InventorySnapshot> snapshots;
    private final Map<UUID, Map<Integer, ItemStack>> preparedItems;

    public ItemPrepareManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.snapshots = new HashMap<>();
        this.preparedItems = new HashMap<>();
    }

    /**
     * Prepare player inventory for dungeon entry
     * Captures full inventory snapshot and isolates specified slots
     *
     * @param player the player entering dungeon
     * @param slots the inventory slots to carry into dungeon (0-40)
     * @return true if preparation succeeded
     */
    public boolean prepareInventory(Player player, int[] slots) {
        UUID uuid = player.getUniqueId();

        // Capture full inventory snapshot
        InventorySnapshot snapshot = InventorySnapshot.capture(player);
        snapshots.put(uuid, snapshot);

        // Extract items from specified slots
        Map<Integer, ItemStack> prepared = new HashMap<>();
        for (int slot : slots) {
            ItemStack item = player.getInventory().getItem(slot);
            if (item != null && item.getType() != Material.AIR) {
                prepared.put(slot, item.clone());
            }
        }
        preparedItems.put(uuid, prepared);

        // Clear inventory
        player.getInventory().clear();

        // Place prepared items back
        for (Map.Entry<Integer, ItemStack> entry : prepared.entrySet()) {
            player.getInventory().setItem(entry.getKey(), entry.getValue());
        }

        plugin.getLogger().info("Prepared inventory for player " + player.getName() +
            " with " + prepared.size() + " items");

        return true;
    }

    /**
     * Restore player inventory after challenge completion (success)
     * Returns original inventory without prepared items
     *
     * @param player the player to restore
     * @param dropExtraItems whether to drop items that don't fit
     * @return number of items dropped
     */
    public int restoreInventorySuccess(Player player, boolean dropExtraItems) {
        UUID uuid = player.getUniqueId();
        InventorySnapshot snapshot = snapshots.remove(uuid);
        preparedItems.remove(uuid);

        if (snapshot == null) {
            plugin.getLogger().warning("No inventory snapshot found for " + player.getName());
            return 0;
        }

        // Clear current inventory
        player.getInventory().clear();

        // Restore original inventory
        List<ItemStack> droppedItems = snapshot.restore(player);

        // Drop items at player location if needed
        if (dropExtraItems && !droppedItems.isEmpty()) {
            for (ItemStack item : droppedItems) {
                player.getWorld().dropItemNaturally(player.getLocation(), item);
            }
            return droppedItems.size();
        }

        return 0;
    }

    /**
     * Restore player inventory after challenge failure
     * Returns original inventory INCLUDING prepared items in original slots
     *
     * @param player the player to restore
     * @return number of items that couldn't fit and were dropped
     */
    public int restoreInventoryFailure(Player player) {
        UUID uuid = player.getUniqueId();
        InventorySnapshot snapshot = snapshots.remove(uuid);
        Map<Integer, ItemStack> prepared = preparedItems.remove(uuid);

        if (snapshot == null) {
            plugin.getLogger().warning("No inventory snapshot found for " + player.getName());
            return 0;
        }

        // Clear current inventory (discard anything gained in dungeon)
        player.getInventory().clear();

        // Restore full original inventory
        List<ItemStack> droppedItems = snapshot.restore(player);

        // Drop items that couldn't fit
        int droppedCount = 0;
        if (!droppedItems.isEmpty()) {
            for (ItemStack item : droppedItems) {
                player.getWorld().dropItemNaturally(player.getLocation(), item);
                droppedCount++;
            }
            player.sendMessage("§e部分物品无法放入背包，已掉落在脚下！");
        }

        plugin.getLogger().info("Restored inventory for player " + player.getName() +
            " (failure mode), dropped " + droppedCount + " items");

        return droppedCount;
    }

    /**
     * Force cleanup for player (e.g., on logout)
     * Returns items if possible, otherwise saves for next login
     *
     * @param uuid the player UUID
     */
    public void forceCleanup(UUID uuid) {
        InventorySnapshot snapshot = snapshots.remove(uuid);
        preparedItems.remove(uuid);

        if (snapshot != null) {
            // Save snapshot to player data for recovery on next login
            plugin.getPlayerDataManager().savePendingInventory(uuid, snapshot);
            plugin.getLogger().info("Saved pending inventory for offline player " + uuid);
        }
    }

    /**
     * Check if player has pending inventory restoration
     *
     * @param player the player to check
     * @return true if pending restoration exists
     */
    public boolean hasPendingRestoration(Player player) {
        return snapshots.containsKey(player.getUniqueId()) ||
               plugin.getPlayerDataManager().hasPendingInventory(player.getUniqueId());
    }

    /**
     * Attempt to restore pending inventory on player login
     *
     * @param player the player logging in
     * @return true if restoration was performed
     */
    public boolean restorePendingInventory(Player player) {
        UUID uuid = player.getUniqueId();

        // Check memory first
        if (snapshots.containsKey(uuid)) {
            restoreInventoryFailure(player);
            player.sendMessage("§a你的物品已恢复！");
            return true;
        }

        // Check saved data
        InventorySnapshot snapshot = plugin.getPlayerDataManager().loadPendingInventory(uuid);
        if (snapshot != null) {
            List<ItemStack> droppedItems = snapshot.restore(player);

            // Drop items that couldn't fit
            if (!droppedItems.isEmpty()) {
                for (ItemStack item : droppedItems) {
                    player.getWorld().dropItemNaturally(player.getLocation(), item);
                }
                player.sendMessage("§e你的物品已恢复，部分物品无法放入背包已掉落！");
            } else {
                player.sendMessage("§a你的物品已恢复！");
            }

            plugin.getPlayerDataManager().clearPendingInventory(uuid);
            return true;
        }

        return false;
    }

    /**
     * Get prepared items for player
     *
     * @param player the player
     * @return map of slot to item
     */
    public Map<Integer, ItemStack> getPreparedItems(Player player) {
        Map<Integer, ItemStack> items = preparedItems.get(player.getUniqueId());
        return items != null ? new HashMap<>(items) : new HashMap<>();
    }

    /**
     * Clear all data (for plugin disable)
     */
    public void shutdown() {
        // Save all pending snapshots
        for (Map.Entry<UUID, InventorySnapshot> entry : snapshots.entrySet()) {
            plugin.getPlayerDataManager().savePendingInventory(entry.getKey(), entry.getValue());
        }

        snapshots.clear();
        preparedItems.clear();

        plugin.getLogger().info("ItemPrepareManager shutdown, saved " + snapshots.size() + " pending inventories");
    }

    /**
     * Get snapshot count (for debugging)
     */
    public int getSnapshotCount() {
        return snapshots.size();
    }
}
