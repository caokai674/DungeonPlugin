package com.example.dungeon.data.models;

import org.bukkit.Material;

import java.util.Map;

/**
 * Monster equipment configuration
 */
public class EquipmentConfig {

    private Material helmet;
    private Material chestplate;
    private Material leggings;
    private Material boots;
    private Material weapon;

    public EquipmentConfig() {
    }

    /**
     * Load equipment config from map
     */
    public static EquipmentConfig fromMap(Map<?, ?> map) {
        EquipmentConfig config = new EquipmentConfig();
        config.helmet = parseMaterial((String) map.get("helmet"));
        config.chestplate = parseMaterial((String) map.get("chestplate"));
        config.leggings = parseMaterial((String) map.get("leggings"));
        config.boots = parseMaterial((String) map.get("boots"));
        config.weapon = parseMaterial((String) map.get("weapon"));
        return config;
    }

    private static Material parseMaterial(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        try {
            return Material.valueOf(name.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public Material getHelmet() {
        return helmet;
    }

    public Material getChestplate() {
        return chestplate;
    }

    public Material getLeggings() {
        return leggings;
    }

    public Material getBoots() {
        return boots;
    }

    public Material getWeapon() {
        return weapon;
    }
}
