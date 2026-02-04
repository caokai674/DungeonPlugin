package com.example.dungeon.data.models;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Dungeon layer configuration for multi-layer dungeons
 */
public class DungeonLayer {

    private String spawnLocation;
    private List<MonsterConfig> monsters;

    public DungeonLayer() {
        this.monsters = new ArrayList<>();
    }

    /**
     * Load layer from configuration section
     */
    public static DungeonLayer fromConfig(ConfigurationSection section) {
        DungeonLayer layer = new DungeonLayer();
        layer.spawnLocation = section.getString("spawn_location", "0,64,0");

        List<Map<?, ?>> monstersList = section.getMapList("monsters");
        for (Map<?, ?> monsterMap : monstersList) {
            layer.monsters.add(MonsterConfig.fromMap(monsterMap));
        }

        return layer;
    }

    public String getSpawnLocation() {
        return spawnLocation;
    }

    public List<MonsterConfig> getMonsters() {
        return monsters;
    }
}
