package com.example.dungeon.data.models;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

/**
 * Reward tier configuration
 */
public class RewardTier {

    private int timeThreshold;
    private List<ItemReward> items;
    private List<String> commands;

    public RewardTier() {
        this.items = new ArrayList<>();
        this.commands = new ArrayList<>();
    }

    /**
     * Load reward tier from configuration section
     */
    public static RewardTier fromConfig(ConfigurationSection section) {
        RewardTier tier = new RewardTier();
        tier.timeThreshold = section.getInt("time_threshold", 0);

        // Load items
        List<String> itemStrings = section.getStringList("items");
        for (String itemStr : itemStrings) {
            ItemReward item = ItemReward.parse(itemStr);
            if (item != null) {
                tier.items.add(item);
            }
        }

        // Load commands
        tier.commands = section.getStringList("commands");

        return tier;
    }

    public int getTimeThreshold() {
        return timeThreshold;
    }

    public List<ItemReward> getItems() {
        return items;
    }

    public List<String> getCommands() {
        return commands;
    }

    /**
     * Simple item reward holder
     */
    public static class ItemReward {
        private final Material material;
        private final int amount;

        public ItemReward(Material material, int amount) {
            this.material = material;
            this.amount = amount;
        }

        /**
         * Parse item string like "DIAMOND:5"
         */
        public static ItemReward parse(String str) {
            if (str == null || str.isEmpty()) {
                return null;
            }
            String[] parts = str.split(":");
            try {
                Material material = Material.valueOf(parts[0].toUpperCase());
                int amount = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
                return new ItemReward(material, amount);
            } catch (Exception e) {
                return null;
            }
        }

        public Material getMaterial() {
            return material;
        }

        public int getAmount() {
            return amount;
        }
    }
}
