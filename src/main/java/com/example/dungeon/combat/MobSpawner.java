package com.example.dungeon.combat;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.EquipmentConfig;
import com.example.dungeon.data.models.MonsterConfig;
import com.example.dungeon.session.DungeonInstance;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

// MythicMobs API
import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.api.mobs.MythicMob;
import io.lumine.mythic.core.mobs.ActiveMob;
import io.lumine.mythic.bukkit.BukkitAdapter;

/**
 * Monster spawner for dungeons
 * Supports both vanilla and MythicMobs monsters
 */
public class MobSpawner {

    private final DungeonPlugin plugin;
    private final Random random;

    // Metadata key for dungeon mobs
    public static final String DUNGEON_MOB_KEY = "dungeon_mob";
    public static final String DUNGEON_INSTANCE_KEY = "dungeon_instance";

    // MythicMobs integration
    private boolean mythicMobsEnabled;

    public MobSpawner(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.random = new Random();
        this.mythicMobsEnabled = plugin.getServer().getPluginManager().getPlugin("MythicMobs") != null;
    }

    /**
     * Spawn all monsters for the current layer in an instance
     * @return number of monsters spawned
     */
    public int spawnMonstersForLayer(DungeonInstance instance) {
        World world = instance.getWorld();
        if (world == null) {
            plugin.getLogger().warning("Cannot spawn monsters: instance world is null");
            return 0;
        }

        List<MonsterConfig> monsters = instance.getCurrentLayerMonsters();
        if (monsters == null || monsters.isEmpty()) {
            plugin.getLogger().info("No monsters configured for instance: " + instance.getInstanceWorldName());
            return 0;
        }

        Location baseLocation = instance.getSpawnLocation();
        if (baseLocation == null) {
            baseLocation = world.getSpawnLocation();
        }

        // Ensure the chunk at spawn location is loaded before spawning monsters
        ensureChunksLoaded(world, baseLocation);

        int totalSpawned = 0;

        for (MonsterConfig config : monsters) {
            int spawned = spawnMonsterGroup(instance, config, baseLocation);
            totalSpawned += spawned;
        }

        plugin.getLogger().info("Spawned " + totalSpawned + " monsters in instance: " + instance.getInstanceWorldName());
        return totalSpawned;
    }

    /**
     * Ensure chunks around the spawn location are loaded
     */
    private void ensureChunksLoaded(World world, Location center) {
        int radius = plugin.getConfigManager().getSpawnRadius();
        int chunkRadius = (radius / 16) + 1;

        int centerChunkX = center.getBlockX() >> 4;
        int centerChunkZ = center.getBlockZ() >> 4;

        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                int chunkX = centerChunkX + dx;
                int chunkZ = centerChunkZ + dz;

                if (!world.isChunkLoaded(chunkX, chunkZ)) {
                    world.loadChunk(chunkX, chunkZ, true);
                }
            }
        }
    }

    /**
     * Spawn a group of monsters based on config
     */
    private int spawnMonsterGroup(DungeonInstance instance, MonsterConfig config, Location baseLocation) {
        int amount = config.getAmount();
        int spawned = 0;

        for (int i = 0; i < amount; i++) {
            Location spawnLoc = getRandomSpawnLocation(baseLocation);
            LivingEntity entity = spawnSingleMonster(instance, config, spawnLoc);

            if (entity != null) {
                instance.registerMonster(entity);
                spawned++;
            }
        }

        return spawned;
    }

    /**
     * Spawn a single monster
     */
    private LivingEntity spawnSingleMonster(DungeonInstance instance, MonsterConfig config, Location location) {
        if (config.isMythicMob()) {
            return spawnMythicMob(instance, config, location);
        } else {
            return spawnVanillaMob(instance, config, location);
        }
    }

    /**
     * Spawn a vanilla Minecraft mob
     */
    private LivingEntity spawnVanillaMob(DungeonInstance instance, MonsterConfig config, Location location) {
        EntityType entityType = config.getEntityType();
        if (entityType == null) {
            plugin.getLogger().warning("Invalid entity type: " + config.getType());
            return null;
        }

        World world = location.getWorld();
        if (world == null) {
            plugin.getLogger().warning("Cannot spawn mob: world is null");
            return null;
        }

        // Ensure chunk is loaded at spawn location
        if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            world.loadChunk(location.getBlockX() >> 4, location.getBlockZ() >> 4, true);
        }

        try {
            var entity = world.spawnEntity(location, entityType);
            if (!(entity instanceof LivingEntity livingEntity)) {
                entity.remove();
                plugin.getLogger().warning("Spawned entity is not a LivingEntity: " + entityType);
                return null;
            }

            // Set metadata to mark as dungeon mob
            livingEntity.setMetadata(DUNGEON_MOB_KEY, new FixedMetadataValue(plugin, true));
            livingEntity.setMetadata(DUNGEON_INSTANCE_KEY, new FixedMetadataValue(plugin, instance.getInstanceWorldName()));

            // Set custom name if configured
            if (config.getName() != null && !config.getName().isEmpty()) {
                livingEntity.customName(
                        net.kyori.adventure.text.Component.text(
                                plugin.getMessageManager().colorize(config.getName())));
                livingEntity.setCustomNameVisible(true);
            }

            // Apply equipment if configured
            if (config.getEquipment() != null && livingEntity instanceof Mob mob) {
                applyEquipment(mob, config.getEquipment());
            }

            // Prevent despawn
            livingEntity.setRemoveWhenFarAway(false);
            livingEntity.setPersistent(true);

            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().info("Spawned " + entityType + " at " + location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ());
            }

            return livingEntity;
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to spawn vanilla mob " + entityType + ": " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Spawn a MythicMobs monster
     */
    private LivingEntity spawnMythicMob(DungeonInstance instance, MonsterConfig config, Location location) {
        if (!mythicMobsEnabled) {
            plugin.getLogger().warning("MythicMobs not enabled, cannot spawn: " + config.getType());
            return null;
        }

        String mythicType = config.getMythicMobType();
        if (mythicType == null) {
            return null;
        }

        World world = location.getWorld();
        if (world == null) {
            plugin.getLogger().warning("Cannot spawn MythicMob: world is null");
            return null;
        }

        // Ensure chunk is loaded at spawn location
        if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            world.loadChunk(location.getBlockX() >> 4, location.getBlockZ() >> 4, true);
        }

        try {
            Optional<MythicMob> mob = MythicBukkit.inst().getMobManager().getMythicMob(mythicType);
            if (!mob.isPresent()) {
                plugin.getLogger().warning("MythicMob not found: " + mythicType);
                return null;
            }

            ActiveMob activeMob = mob.get().spawn(BukkitAdapter.adapt(location), 1);
            LivingEntity entity = (LivingEntity) activeMob.getEntity().getBukkitEntity();

            // Set metadata
            entity.setMetadata(DUNGEON_MOB_KEY, new FixedMetadataValue(plugin, true));
            entity.setMetadata(DUNGEON_INSTANCE_KEY, new FixedMetadataValue(plugin, instance.getInstanceWorldName()));

            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().info("Spawned MythicMob " + mythicType + " at " + location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ());
            }

            return entity;
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to spawn MythicMob '" + mythicType + "': " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Apply equipment to a mob
     */
    private void applyEquipment(Mob mob, EquipmentConfig equipment) {
        EntityEquipment entityEquipment = mob.getEquipment();
        if (entityEquipment == null) {
            return;
        }

        if (equipment.getHelmet() != null) {
            entityEquipment.setHelmet(new ItemStack(equipment.getHelmet()));
            entityEquipment.setHelmetDropChance(0f);
        }
        if (equipment.getChestplate() != null) {
            entityEquipment.setChestplate(new ItemStack(equipment.getChestplate()));
            entityEquipment.setChestplateDropChance(0f);
        }
        if (equipment.getLeggings() != null) {
            entityEquipment.setLeggings(new ItemStack(equipment.getLeggings()));
            entityEquipment.setLeggingsDropChance(0f);
        }
        if (equipment.getBoots() != null) {
            entityEquipment.setBoots(new ItemStack(equipment.getBoots()));
            entityEquipment.setBootsDropChance(0f);
        }
        if (equipment.getWeapon() != null) {
            entityEquipment.setItemInMainHand(new ItemStack(equipment.getWeapon()));
            entityEquipment.setItemInMainHandDropChance(0f);
        }
    }

    /**
     * Create an item from material name
     */
    private ItemStack createItem(String materialName) {
        try {
            Material material = Material.valueOf(materialName.toUpperCase());
            return new ItemStack(material);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid material: " + materialName);
            return null;
        }
    }

    /**
     * Get a random spawn location around a base location
     */
    private Location getRandomSpawnLocation(Location base) {
        int radius = plugin.getConfigManager().getSpawnRadius();
        int minRadius = plugin.getConfigManager().getSpawnMinRadius();

        double angle = random.nextDouble() * 2 * Math.PI;
        double distance = minRadius + random.nextDouble() * (radius - minRadius);

        double x = base.getX() + distance * Math.cos(angle);
        double z = base.getZ() + distance * Math.sin(angle);

        Location spawnLoc = new Location(base.getWorld(), x, base.getY(), z);

        // Find safe Y position
        spawnLoc = findSafeYPosition(spawnLoc);

        return spawnLoc;
    }

    /**
     * Find a safe Y position for spawning
     */
    private Location findSafeYPosition(Location location) {
        World world = location.getWorld();
        if (world == null) {
            return location;
        }

        int x = location.getBlockX();
        int z = location.getBlockZ();
        int startY = (int) location.getY();

        // Search up and down for a safe position
        for (int offset = 0; offset < 10; offset++) {
            // Check above
            int yUp = startY + offset;
            if (yUp < world.getMaxHeight() && isSafeSpawnLocation(world, x, yUp, z)) {
                return new Location(world, x + 0.5, yUp, z + 0.5, location.getYaw(), location.getPitch());
            }

            // Check below
            int yDown = startY - offset;
            if (yDown > world.getMinHeight() && isSafeSpawnLocation(world, x, yDown, z)) {
                return new Location(world, x + 0.5, yDown, z + 0.5, location.getYaw(), location.getPitch());
            }
        }

        return location;
    }

    /**
     * Check if a location is safe for spawning
     */
    private boolean isSafeSpawnLocation(World world, int x, int y, int z) {
        var blockBelow = world.getBlockAt(x, y - 1, z);
        var blockFeet = world.getBlockAt(x, y, z);
        var blockHead = world.getBlockAt(x, y + 1, z);

        return blockBelow.getType().isSolid() &&
                !blockFeet.getType().isSolid() &&
                !blockHead.getType().isSolid();
    }

    /**
     * Remove all dungeon mobs in a world
     */
    public void removeAllDungeonMobs(World world) {
        if (world == null) {
            return;
        }

        int removed = 0;
        for (LivingEntity entity : world.getLivingEntities()) {
            if (entity.hasMetadata(DUNGEON_MOB_KEY)) {
                entity.remove();
                removed++;
            }
        }

        if (removed > 0) {
            plugin.getLogger().info("Removed " + removed + " dungeon mobs from world: " + world.getName());
        }
    }

    /**
     * Check if MythicMobs is enabled
     */
    public boolean isMythicMobsEnabled() {
        return mythicMobsEnabled;
    }
}
