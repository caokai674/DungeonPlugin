package com.example.dungeon.data.models;

import org.bukkit.potion.PotionEffectType;

import java.util.Map;

/**
 * Buff configuration
 */
public class BuffConfig {

    private String type;
    private int level;
    private String displayName;
    private String description;

    public BuffConfig() {
    }

    /**
     * Load buff config from map
     */
    public static BuffConfig fromMap(Map<?, ?> map) {
        BuffConfig config = new BuffConfig();
        config.type = (String) map.get("type");
        config.level = map.get("level") instanceof Number ? ((Number) map.get("level")).intValue() : 1;
        config.displayName = (String) map.get("display_name");
        config.description = (String) map.get("description");
        return config;
    }

    /**
     * Get the potion effect type for this buff
     */
    public PotionEffectType getPotionEffectType() {
        if (type == null) {
            return null;
        }

        return switch (type.toUpperCase()) {
            case "INCREASE_DAMAGE", "STRENGTH" -> PotionEffectType.STRENGTH;
            case "RESISTANCE" -> PotionEffectType.RESISTANCE;
            case "SPEED" -> PotionEffectType.SPEED;
            case "REGENERATION" -> PotionEffectType.REGENERATION;
            case "ABSORPTION" -> PotionEffectType.ABSORPTION;
            case "FIRE_RESISTANCE" -> PotionEffectType.FIRE_RESISTANCE;
            case "HEALTH_BOOST" -> PotionEffectType.HEALTH_BOOST;
            case "JUMP" -> PotionEffectType.JUMP_BOOST;
            case "HASTE" -> PotionEffectType.HASTE;
            case "NIGHT_VISION" -> PotionEffectType.NIGHT_VISION;
            default -> {
                try {
                    yield PotionEffectType.getByName(type.toUpperCase());
                } catch (Exception e) {
                    yield null;
                }
            }
        };
    }

    public String getType() {
        return type;
    }

    public int getLevel() {
        return level;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
