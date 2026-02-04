package com.example.dungeon.data;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.PlayerProgress;
import com.example.dungeon.inventory.InventorySnapshot;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Player data manager for JSON player data
 */
public class PlayerDataManager {

    private final DungeonPlugin plugin;
    private final File dataFolder;
    private final Gson gson;
    private final Map<UUID, PlayerProgress> cache;

    public PlayerDataManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.dataFolder = new File(plugin.getDataFolder(), "playerdata");
        this.gson = new GsonBuilder().setPrettyPrinting().create();
        this.cache = new ConcurrentHashMap<>();

        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }
    }

    /**
     * Get player progress, loading from disk if needed
     */
    public PlayerProgress getProgress(Player player) {
        return getProgress(player.getUniqueId(), player.getName());
    }

    /**
     * Get player progress by UUID
     */
    public PlayerProgress getProgress(UUID uuid, String name) {
        return cache.computeIfAbsent(uuid, u -> loadOrCreate(u, name));
    }

    /**
     * Load player data from disk or create new
     */
    private PlayerProgress loadOrCreate(UUID uuid, String name) {
        File file = getPlayerFile(uuid);
        if (file.exists()) {
            try (FileReader reader = new FileReader(file)) {
                PlayerProgress progress = gson.fromJson(reader, PlayerProgress.class);
                if (progress != null) {
                    // Update name if changed
                    if (name != null && !name.equals(progress.getName())) {
                        progress.setName(name);
                    }
                    return progress;
                }
            } catch (Exception e) {
                plugin.getLogger().severe("Failed to load player data for " + uuid + ": " + e.getMessage());
            }
        }
        return new PlayerProgress(uuid, name);
    }

    /**
     * Save player progress to disk
     */
    public void saveProgress(UUID uuid) {
        PlayerProgress progress = cache.get(uuid);
        if (progress == null) {
            return;
        }

        // Save asynchronously
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            File file = getPlayerFile(uuid);
            try (FileWriter writer = new FileWriter(file)) {
                gson.toJson(progress, writer);
            } catch (IOException e) {
                plugin.getLogger().severe("Failed to save player data for " + uuid + ": " + e.getMessage());
            }
        });
    }

    /**
     * Save player progress synchronously (for shutdown)
     */
    public void saveProgressSync(UUID uuid) {
        PlayerProgress progress = cache.get(uuid);
        if (progress == null) {
            return;
        }

        File file = getPlayerFile(uuid);
        try (FileWriter writer = new FileWriter(file)) {
            gson.toJson(progress, writer);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save player data for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Save all cached player data
     */
    public void saveAll() {
        for (UUID uuid : cache.keySet()) {
            saveProgressSync(uuid);
        }
    }

    /**
     * Remove player from cache
     */
    public void unload(UUID uuid) {
        saveProgressSync(uuid);
        cache.remove(uuid);
    }

    /**
     * Clear cache (without saving)
     */
    public void clearCache() {
        cache.clear();
    }

    /**
     * Get the file for a player's data
     */
    private File getPlayerFile(UUID uuid) {
        return new File(dataFolder, uuid.toString() + ".json");
    }

    /**
     * Get the file for a player's pending inventory
     */
    private File getPendingInventoryFile(UUID uuid) {
        return new File(dataFolder, uuid.toString() + "_pending_inventory.json");
    }

    /**
     * Save pending inventory for player (failed dungeon run)
     *
     * @param uuid the player UUID
     * @param snapshot the inventory snapshot to save
     */
    public void savePendingInventory(UUID uuid, InventorySnapshot snapshot) {
        if (snapshot == null) {
            return;
        }

        File file = getPendingInventoryFile(uuid);
        try (FileWriter writer = new FileWriter(file)) {
            gson.toJson(snapshot.toSerializable(), writer);
            plugin.getLogger().info("Saved pending inventory for " + uuid);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save pending inventory for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Load pending inventory for player
     *
     * @param uuid the player UUID
     * @return the inventory snapshot, or null if none exists
     */
    @SuppressWarnings("unchecked")
    public InventorySnapshot loadPendingInventory(UUID uuid) {
        File file = getPendingInventoryFile(uuid);
        if (!file.exists()) {
            return null;
        }

        try (FileReader reader = new FileReader(file)) {
            Map<String, Object> data = gson.fromJson(reader, Map.class);
            if (data != null) {
                return InventorySnapshot.fromSerializable(data);
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to load pending inventory for " + uuid + ": " + e.getMessage());
        }

        return null;
    }

    /**
     * Check if player has pending inventory restoration
     *
     * @param uuid the player UUID
     * @return true if pending inventory file exists
     */
    public boolean hasPendingInventory(UUID uuid) {
        return getPendingInventoryFile(uuid).exists();
    }

    /**
     * Clear pending inventory for player
     *
     * @param uuid the player UUID
     */
    public void clearPendingInventory(UUID uuid) {
        File file = getPendingInventoryFile(uuid);
        if (file.exists()) {
            if (file.delete()) {
                plugin.getLogger().info("Cleared pending inventory for " + uuid);
            } else {
                plugin.getLogger().warning("Failed to delete pending inventory file for " + uuid);
            }
        }
    }

    /**
     * Get all player UUIDs that have data files
     *
     * @return set of player UUIDs
     */
    public Set<UUID> getAllPlayerUUIDs() {
        Set<UUID> uuids = new HashSet<>();

        File[] files = dataFolder.listFiles((dir, name) -> name.endsWith(".json") && !name.contains("_pending_"));
        if (files != null) {
            for (File file : files) {
                String fileName = file.getName();
                String uuidStr = fileName.replace(".json", "");
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    uuids.add(uuid);
                } catch (IllegalArgumentException e) {
                    // Invalid UUID format, skip
                }
            }
        }

        return uuids;
    }
}
