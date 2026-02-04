package com.example.dungeon.buff;

import com.example.dungeon.data.models.BuffConfig;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Buff effect management
 * Handles applying and removing buff effects from players
 */
public class BuffManager {

    /**
     * Apply a buff to a player
     *
     * @param player the player to buff
     * @param buff the buff configuration
     */
    public void applyBuff(Player player, BuffConfig buff) {
        if (buff == null || player == null) {
            return;
        }

        PotionEffectType effectType = buff.getPotionEffectType();
        if (effectType == null) {
            return;
        }

        // Remove existing effect of same type
        player.removePotionEffect(effectType);

        // Apply new effect with infinite duration
        PotionEffect effect = new PotionEffect(
                effectType,
                Integer.MAX_VALUE,  // Duration - will last until manually removed
                buff.getLevel() - 1,  // Amplifier (0-indexed, so level 1 = amplifier 0)
                false,  // Not ambient
                false,  // Don't show particles
                true    // Show icon
        );

        player.addPotionEffect(effect);
    }

    /**
     * Remove all dungeon buffs from a player
     * This removes common buff effects that might have been applied
     *
     * @param player the player to clear buffs from
     */
    public void clearBuffs(Player player) {
        if (player == null) {
            return;
        }

        // Remove common buff effects
        PotionEffectType[] buffEffects = {
                PotionEffectType.STRENGTH,
                PotionEffectType.RESISTANCE,
                PotionEffectType.SPEED,
                PotionEffectType.REGENERATION,
                PotionEffectType.ABSORPTION,
                PotionEffectType.FIRE_RESISTANCE,
                PotionEffectType.HEALTH_BOOST,
                PotionEffectType.JUMP_BOOST,
                PotionEffectType.HASTE,
                PotionEffectType.NIGHT_VISION
        };

        for (PotionEffectType effectType : buffEffects) {
            if (player.hasPotionEffect(effectType)) {
                player.removePotionEffect(effectType);
            }
        }
    }

    /**
     * Check if a buff effect is valid and can be applied
     *
     * @param buff the buff configuration to validate
     * @return true if valid, false otherwise
     */
    public boolean isValidBuff(BuffConfig buff) {
        if (buff == null) {
            return false;
        }

        if (buff.getPotionEffectType() == null) {
            return false;
        }

        return buff.getLevel() > 0 && buff.getLevel() <= 5;  // Max level 5
    }

    /**
     * Get a formatted description of a buff effect
     *
     * @param buff the buff configuration
     * @return formatted description with color codes
     */
    public String getBuffDescription(BuffConfig buff) {
        if (buff == null || buff.getDisplayName() == null) {
            return "§7Unknown Buff";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("§e").append(buff.getDisplayName());

        if (buff.getLevel() > 0) {
            sb.append(" ").append(getRomanNumeral(buff.getLevel()));
        }

        if (buff.getDescription() != null && !buff.getDescription().isEmpty()) {
            sb.append(" §7- ").append(buff.getDescription());
        }

        return sb.toString();
    }

    /**
     * Convert integer to roman numeral
     *
     * @param number the number to convert (1-5)
     * @return roman numeral string
     */
    private String getRomanNumeral(int number) {
        return switch (number) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(number);
        };
    }
}
