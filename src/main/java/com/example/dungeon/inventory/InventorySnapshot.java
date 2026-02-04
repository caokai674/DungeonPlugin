package com.example.dungeon.inventory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.Base64;

/**
 * Snapshot of player inventory for backup and restore
 * Handles serialization for persistence across server restarts
 */
public class InventorySnapshot {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final UUID playerUuid;
    private final long timestamp;
    private final Map<Integer, ItemStack> contents;
    private final Map<Integer, ItemStack> armorContents;
    private ItemStack offhand;

    public InventorySnapshot(UUID playerUuid) {
        this.playerUuid = playerUuid;
        this.timestamp = System.currentTimeMillis();
        this.contents = new HashMap<>();
        this.armorContents = new HashMap<>();
    }

    /**
     * Create a snapshot from a player's current inventory
     */
    public static InventorySnapshot capture(Player player) {
        InventorySnapshot snapshot = new InventorySnapshot(player.getUniqueId());

        // Capture main inventory (slots 0-35)
        for (int i = 0; i < 36; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && item.getType() != Material.AIR) {
                snapshot.contents.put(i, item.clone());
            }
        }

        // Capture armor (slots 36-39)
        ItemStack[] armor = player.getInventory().getArmorContents();
        for (int i = 0; i < armor.length; i++) {
            if (armor[i] != null && armor[i].getType() != Material.AIR) {
                snapshot.armorContents.put(i, armor[i].clone());
            }
        }

        // Capture offhand (slot 40)
        ItemStack offhandItem = player.getInventory().getItemInOffHand();
        if (offhandItem.getType() != Material.AIR) {
            snapshot.offhand = offhandItem.clone();
        }

        return snapshot;
    }

    /**
     * Restore inventory to player, handling full slots
     * @param player the player to restore inventory to
     * @return list of items that couldn't fit and were dropped
     */
    public List<ItemStack> restore(Player player) {
        List<ItemStack> droppedItems = new ArrayList<>();

        // Clear current inventory
        player.getInventory().clear();

        // Restore main inventory
        for (Map.Entry<Integer, ItemStack> entry : contents.entrySet()) {
            int slot = entry.getKey();
            ItemStack item = entry.getValue();

            if (slot >= 0 && slot < 36) {
                ItemStack currentItem = player.getInventory().getItem(slot);
                if (currentItem == null || currentItem.getType() == Material.AIR) {
                    player.getInventory().setItem(slot, item.clone());
                } else {
                    // Slot is occupied, try to find empty slot
                    int emptySlot = player.getInventory().firstEmpty();
                    if (emptySlot != -1) {
                        player.getInventory().setItem(emptySlot, item.clone());
                    } else {
                        // No empty slot, drop item
                        droppedItems.add(item.clone());
                    }
                }
            }
        }

        // Restore armor
        ItemStack[] armorArray = new ItemStack[4];
        for (Map.Entry<Integer, ItemStack> entry : armorContents.entrySet()) {
            if (entry.getKey() >= 0 && entry.getKey() < 4) {
                armorArray[entry.getKey()] = entry.getValue().clone();
            }
        }
        player.getInventory().setArmorContents(armorArray);

        // Restore offhand
        if (offhand != null) {
            player.getInventory().setItemInOffHand(offhand.clone());
        }

        return droppedItems;
    }

    /**
     * Get items from specific slots
     */
    public Map<Integer, ItemStack> getItemsFromSlots(int[] slots) {
        Map<Integer, ItemStack> items = new HashMap<>();
        for (int slot : slots) {
            ItemStack item = contents.get(slot);
            if (item != null) {
                items.put(slot, item.clone());
            }
        }
        return items;
    }

    /**
     * Check if snapshot has any items
     */
    public boolean isEmpty() {
        return contents.isEmpty() && armorContents.isEmpty() && offhand == null;
    }

    /**
     * Get total item count in snapshot
     */
    public int getTotalItemCount() {
        int count = contents.size() + armorContents.size();
        if (offhand != null) {
            count++;
        }
        return count;
    }

    /**
     * Convert to serializable map for JSON storage
     * Uses ItemStack.serializeAsBytes() for complete NBT preservation (version 2)
     */
    public Map<String, Object> toSerializable() {
        Map<String, Object> data = new HashMap<>();
        data.put("version", 2); // Version marker for new format
        data.put("uuid", playerUuid.toString());
        data.put("timestamp", timestamp);

        // Serialize contents using byte array + Base64
        Map<String, String> contentsMap = new HashMap<>();
        for (Map.Entry<Integer, ItemStack> entry : contents.entrySet()) {
            byte[] bytes = entry.getValue().serializeAsBytes();
            contentsMap.put(String.valueOf(entry.getKey()), Base64.getEncoder().encodeToString(bytes));
        }
        data.put("contents", contentsMap);

        // Serialize armor
        Map<String, String> armorMap = new HashMap<>();
        for (Map.Entry<Integer, ItemStack> entry : armorContents.entrySet()) {
            byte[] bytes = entry.getValue().serializeAsBytes();
            armorMap.put(String.valueOf(entry.getKey()), Base64.getEncoder().encodeToString(bytes));
        }
        data.put("armor", armorMap);

        // Serialize offhand
        if (offhand != null) {
            byte[] bytes = offhand.serializeAsBytes();
            data.put("offhand", Base64.getEncoder().encodeToString(bytes));
        }

        return data;
    }

    /**
     * Create from serializable map
     * Supports both version 1 (legacy Material:Amount format) and version 2 (Base64 byte array format)
     */
    @SuppressWarnings("unchecked")
    public static InventorySnapshot fromSerializable(Map<String, Object> data) {
        UUID uuid = UUID.fromString((String) data.get("uuid"));
        InventorySnapshot snapshot = new InventorySnapshot(uuid);

        // Check version (default to 1 for backward compatibility)
        int version = 1;
        if (data.containsKey("version")) {
            Object versionObj = data.get("version");
            if (versionObj instanceof Number) {
                version = ((Number) versionObj).intValue();
            }
        }

        if (version >= 2) {
            // Version 2: Base64-encoded byte array format (preserves full NBT)
            return deserializeV2(snapshot, data);
        } else {
            // Version 1: Legacy Material:Amount format (no NBT)
            return deserializeV1(snapshot, data);
        }
    }

    /**
     * Deserialize version 2 format (Base64 byte arrays with full NBT)
     */
    @SuppressWarnings("unchecked")
    private static InventorySnapshot deserializeV2(InventorySnapshot snapshot, Map<String, Object> data) {
        // Deserialize contents
        Map<String, String> contentsMap = (Map<String, String>) data.get("contents");
        if (contentsMap != null) {
            for (Map.Entry<String, String> entry : contentsMap.entrySet()) {
                int slot = Integer.parseInt(entry.getKey());
                try {
                    byte[] bytes = Base64.getDecoder().decode(entry.getValue());
                    ItemStack item = ItemStack.deserializeBytes(bytes);
                    snapshot.contents.put(slot, item);
                } catch (Exception e) {
                    Bukkit.getLogger().warning("Failed to deserialize item at slot " + slot + ": " + e.getMessage());
                }
            }
        }

        // Deserialize armor
        Map<String, String> armorMap = (Map<String, String>) data.get("armor");
        if (armorMap != null) {
            for (Map.Entry<String, String> entry : armorMap.entrySet()) {
                int slot = Integer.parseInt(entry.getKey());
                try {
                    byte[] bytes = Base64.getDecoder().decode(entry.getValue());
                    ItemStack item = ItemStack.deserializeBytes(bytes);
                    snapshot.armorContents.put(slot, item);
                } catch (Exception e) {
                    Bukkit.getLogger().warning("Failed to deserialize armor at slot " + slot + ": " + e.getMessage());
                }
            }
        }

        // Deserialize offhand
        String offhandStr = (String) data.get("offhand");
        if (offhandStr != null) {
            try {
                byte[] bytes = Base64.getDecoder().decode(offhandStr);
                snapshot.offhand = ItemStack.deserializeBytes(bytes);
            } catch (Exception e) {
                Bukkit.getLogger().warning("Failed to deserialize offhand: " + e.getMessage());
            }
        }

        return snapshot;
    }

    /**
     * Deserialize version 1 format (legacy Material:Amount, no NBT preservation)
     */
    @SuppressWarnings("unchecked")
    private static InventorySnapshot deserializeV1(InventorySnapshot snapshot, Map<String, Object> data) {
        // Deserialize contents
        Map<String, String> contentsMap = (Map<String, String>) data.get("contents");
        if (contentsMap != null) {
            for (Map.Entry<String, String> entry : contentsMap.entrySet()) {
                int slot = Integer.parseInt(entry.getKey());
                String[] parts = entry.getValue().split(":");
                try {
                    Material material = Material.valueOf(parts[0]);
                    int amount = Integer.parseInt(parts[1]);
                    snapshot.contents.put(slot, new ItemStack(material, amount));
                } catch (Exception e) {
                    Bukkit.getLogger().warning("Failed to deserialize item: " + entry.getValue());
                }
            }
        }

        // Deserialize armor
        Map<String, String> armorMap = (Map<String, String>) data.get("armor");
        if (armorMap != null) {
            for (Map.Entry<String, String> entry : armorMap.entrySet()) {
                int slot = Integer.parseInt(entry.getKey());
                String[] parts = entry.getValue().split(":");
                try {
                    Material material = Material.valueOf(parts[0]);
                    int amount = Integer.parseInt(parts[1]);
                    snapshot.armorContents.put(slot, new ItemStack(material, amount));
                } catch (Exception e) {
                    Bukkit.getLogger().warning("Failed to deserialize armor: " + entry.getValue());
                }
            }
        }

        // Deserialize offhand
        String offhandStr = (String) data.get("offhand");
        if (offhandStr != null) {
            String[] parts = offhandStr.split(":");
            try {
                Material material = Material.valueOf(parts[0]);
                int amount = Integer.parseInt(parts[1]);
                snapshot.offhand = new ItemStack(material, amount);
            } catch (Exception e) {
                Bukkit.getLogger().warning("Failed to deserialize offhand: " + offhandStr);
            }
        }

        return snapshot;
    }

    // Getters

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public Map<Integer, ItemStack> getContents() {
        return new HashMap<>(contents);
    }

    public Map<Integer, ItemStack> getArmorContents() {
        return new HashMap<>(armorContents);
    }

    public ItemStack getOffhand() {
        return offhand != null ? offhand.clone() : null;
    }
}
