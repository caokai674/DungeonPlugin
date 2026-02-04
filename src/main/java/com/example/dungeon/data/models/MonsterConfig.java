package com.example.dungeon.data.models;

import org.bukkit.entity.EntityType;

import java.util.Map;

/**
 * Monster spawn configuration
 */
public class MonsterConfig {

    private String type;
    private int amount;
    private String name;
    private EquipmentConfig equipment;

    public MonsterConfig() {
    }

    /**
     * Load monster config from map
     */
    public static MonsterConfig fromMap(Map<?, ?> map) {
        MonsterConfig config = new MonsterConfig();
        config.type = (String) map.get("type");
        config.amount = map.get("amount") instanceof Number ? ((Number) map.get("amount")).intValue() : 1;
        config.name = (String) map.get("name");

        Object equipmentObj = map.get("equipment");
        if (equipmentObj instanceof Map) {
            config.equipment = EquipmentConfig.fromMap((Map<?, ?>) equipmentObj);
        }

        return config;
    }

    /**
     * Check if this is a MythicMobs monster
     */
    public boolean isMythicMob() {
        return type != null && type.startsWith("mythic:");
    }

    /**
     * Get MythicMobs mob type name
     */
    public String getMythicMobType() {
        if (isMythicMob()) {
            return type.substring(7);
        }
        return null;
    }

    /**
     * Get vanilla entity type
     */
    public EntityType getEntityType() {
        if (isMythicMob()) {
            return null;
        }
        try {
            return EntityType.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public String getType() {
        return type;
    }

    public int getAmount() {
        return amount;
    }

    public String getName() {
        return name;
    }

    public EquipmentConfig getEquipment() {
        return equipment;
    }
}
