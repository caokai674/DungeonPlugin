package com.example.dungeon.manager;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.models.Dungeon;

// Multiverse-Core API
import com.onarandombox.MultiverseCore.MultiverseCore;
import com.onarandombox.MultiverseCore.api.MVWorldManager;
import com.onarandombox.MultiverseCore.api.MultiverseWorld;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * World manager - handles world operations via Multiverse-Core
 */
public class WorldManager {

    private final DungeonPlugin plugin;
    private MultiverseCore mvCore;
    private MVWorldManager mvWorldManager;

    // Template world prefix
    public static final String TEMPLATE_PREFIX = "dungeon_template_";
    // Instance world prefix
    public static final String INSTANCE_PREFIX = "dungeon_instance_";

    public WorldManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        initializeMultiverse();
    }

    /**
     * Initialize Multiverse-Core integration
     */
    private void initializeMultiverse() {
        mvCore = (MultiverseCore) Bukkit.getPluginManager().getPlugin("Multiverse-Core");
        if (mvCore != null) {
            mvWorldManager = mvCore.getMVWorldManager();
            plugin.getLogger().info("Multiverse-Core integration initialized.");
        } else {
            plugin.getLogger().severe("Failed to get Multiverse-Core instance!");
        }
    }

    /**
     * Create a template world for a dungeon
     */
    public boolean createTemplateWorld(String dungeonId) {
        if (mvWorldManager == null) {
            plugin.getLogger().severe("MVWorldManager is not available!");
            return false;
        }

        String worldName = TEMPLATE_PREFIX + dungeonId;

        // Check if already exists
        if (mvWorldManager.getMVWorld(worldName) != null) {
            plugin.getLogger().warning("Template world " + worldName + " already exists!");
            return true;
        }

        // Create void world using configured generator
        String generator = plugin.getConfigManager().getEffectiveWorldGenerator();
        boolean success = mvWorldManager.addWorld(
                worldName,                    // World name
                World.Environment.NORMAL,     // Environment
                null,                         // Seed
                WorldType.FLAT,               // World type
                false,                        // Generate structures
                generator                     // Generator from config
        );

        if (success) {
            plugin.getLogger().info("Created template world: " + worldName);

            // Set world border
            World world = Bukkit.getWorld(worldName);
            if (world != null) {
                Dungeon dungeon = plugin.getDungeonManager().getDungeon(dungeonId);
                if (dungeon != null) {
                    setWorldBorder(world, dungeon.getBorderSize());
                }
            }
        } else {
            plugin.getLogger().severe("Failed to create template world: " + worldName);
        }

        return success;
    }

    /**
     * Delete a template world
     */
    public boolean deleteTemplateWorld(String dungeonId) {
        if (mvWorldManager == null) {
            return false;
        }

        String worldName = TEMPLATE_PREFIX + dungeonId;
        return deleteWorld(worldName);
    }

    /**
     * Create an instance world from template
     * Returns a CompletableFuture that completes with the world or null on failure
     */
    public CompletableFuture<World> createInstanceWorld(String dungeonId, UUID playerUuid) {
        String instanceName = INSTANCE_PREFIX + playerUuid.toString().substring(0, 8) + "_" + dungeonId;

        CompletableFuture<World> future = CompletableFuture.supplyAsync(() -> {
            String templateName = TEMPLATE_PREFIX + dungeonId;

            // Validate template exists
            File templateFolder = new File(Bukkit.getWorldContainer(), templateName);
            if (!templateFolder.exists()) {
                plugin.getLogger().severe("Template world folder not found: " + templateName);
                throw new RuntimeException("Template world not found: " + templateName);
            }

            // Target instance folder
            File instanceFolder = new File(Bukkit.getWorldContainer(), instanceName);

            // Clean up existing instance if any
            if (instanceFolder.exists()) {
                if (plugin.getConfigManager().isDebug()) {
                    plugin.getLogger().info("Cleaning up existing instance: " + instanceName);
                }
                try {
                    deleteWorldFolder(instanceFolder);
                } catch (Exception e) {
                    plugin.getLogger().warning("Failed to clean up existing instance: " + e.getMessage());
                }
            }

            // Copy world folder with error handling
            try {
                if (plugin.getConfigManager().isDebug()) {
                    plugin.getLogger().info("Copying world template " + templateName + " to " + instanceName);
                }
                copyWorldFolder(templateFolder.toPath(), instanceFolder.toPath());

                // Delete uid.dat to regenerate
                File uidFile = new File(instanceFolder, "uid.dat");
                if (uidFile.exists()) {
                    uidFile.delete();
                }

                return instanceName;
            } catch (IOException e) {
                plugin.getLogger().severe("Failed to copy world: " + e.getMessage());
                // Clean up partial copy
                if (instanceFolder.exists()) {
                    deleteWorldFolder(instanceFolder);
                }
                throw new RuntimeException("Failed to copy world", e);
            }
        }).thenComposeAsync(copiedInstanceName -> {
            // Create a CompletableFuture for non-blocking world loading
            CompletableFuture<World> worldFuture = new CompletableFuture<>();

            // Schedule world loading on main thread (non-blocking)
            Bukkit.getScheduler().runTask(plugin, () -> {
                try {
                    // Import world via Multiverse with configured generator
                    String generator = plugin.getConfigManager().getEffectiveWorldGenerator();
                    boolean success = mvWorldManager.addWorld(
                            copiedInstanceName,
                            World.Environment.NORMAL,
                            null,
                            WorldType.FLAT,
                            false,
                            generator
                    );

                    if (!success) {
                        plugin.getLogger().severe("Multiverse failed to add world: " + copiedInstanceName);
                        worldFuture.complete(null);
                        return;
                    }

                    World world = Bukkit.getWorld(copiedInstanceName);
                    if (world == null) {
                        plugin.getLogger().severe("World loaded but not found in Bukkit: " + copiedInstanceName);
                        worldFuture.complete(null);
                        return;
                    }

                    // Apply world settings
                    Dungeon dungeon = plugin.getDungeonManager().getDungeon(dungeonId);
                    if (dungeon != null) {
                        setWorldBorder(world, dungeon.getBorderSize());
                    }

                    if (plugin.getConfigManager().isDebug()) {
                        plugin.getLogger().info("Successfully created instance world: " + copiedInstanceName);
                    }

                    worldFuture.complete(world);
                } catch (Exception e) {
                    plugin.getLogger().severe("Error loading world: " + e.getMessage());
                    e.printStackTrace();
                    worldFuture.completeExceptionally(e);
                }
            });

            // Add timeout and exception handling
            return worldFuture.orTimeout(plugin.getConfigManager().getCopyTimeout(), TimeUnit.SECONDS)
                .exceptionally(throwable -> {
                    if (throwable instanceof TimeoutException) {
                        plugin.getLogger().severe("Timeout creating instance world for " + dungeonId +
                            " (exceeded " + plugin.getConfigManager().getCopyTimeout() + " seconds)");
                    } else {
                        plugin.getLogger().severe("Failed to load instance world: " + throwable.getMessage());
                    }
                    // cleanupFailedInstance already handles thread scheduling
                    cleanupFailedInstance(copiedInstanceName);
                    return null;
                });
        })
        .exceptionally(throwable -> {
            plugin.getLogger().severe("Exception during instance creation: " + throwable.getMessage());
            throwable.printStackTrace();
            // Clean up on exception
            cleanupFailedInstance(instanceName);
            return null;
        });

        return future;
    }

    /**
     * Clean up a failed instance creation
     * This method is idempotent and thread-safe
     */
    private void cleanupFailedInstance(String instanceName) {
        // Ensure main thread operations run on main thread
        Bukkit.getScheduler().runTask(plugin, () -> {
            // Unload world if loaded
            World world = Bukkit.getWorld(instanceName);
            if (world != null) {
                // Teleport any players out
                World defaultWorld = Bukkit.getWorlds().get(0);
                for (Player player : world.getPlayers()) {
                    player.teleport(defaultWorld.getSpawnLocation());
                }
                // Unload world
                Bukkit.unloadWorld(world, false);
            }

            // Remove from Multiverse config
            if (mvWorldManager != null) {
                mvWorldManager.removeWorldFromConfig(instanceName);
            }

            // Then delete files asynchronously
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    File instanceFolder = new File(Bukkit.getWorldContainer(), instanceName);
                    if (instanceFolder.exists()) {
                        if (plugin.getConfigManager().isDebug()) {
                            plugin.getLogger().info("Cleaning up failed instance: " + instanceName);
                        }
                        deleteWorldFolder(instanceFolder);
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("Error cleaning up failed instance " + instanceName + ": " + e.getMessage());
                }
            });
        });
    }

    /**
     * Delete an instance world
     */
    public void deleteInstanceWorld(String worldName) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            deleteWorld(worldName);
        });
    }

    /**
     * Delete a world via Multiverse and remove files
     */
    private boolean deleteWorld(String worldName) {
        if (mvWorldManager == null) {
            return false;
        }

        // Teleport players out first
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            World defaultWorld = Bukkit.getWorlds().get(0);
            for (Player player : world.getPlayers()) {
                player.teleport(defaultWorld.getSpawnLocation());
            }
        }

        // Remove via Multiverse
        boolean removed = mvWorldManager.deleteWorld(worldName);

        if (!removed) {
            // Try to remove manually
            mvWorldManager.removeWorldFromConfig(worldName);
            if (world != null) {
                Bukkit.unloadWorld(world, false);
            }
        }

        // Delete world folder
        File worldFolder = new File(Bukkit.getWorldContainer(), worldName);
        if (worldFolder.exists()) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                deleteWorldFolder(worldFolder);
            });
        }

        return true;
    }

    /**
     * Set world border
     */
    public void setWorldBorder(World world, int size) {
        if (world == null) {
            return;
        }
        WorldBorder border = world.getWorldBorder();
        border.setCenter(world.getSpawnLocation());
        border.setSize(size);
    }

    /**
     * Teleport player to a world
     */
    public boolean teleportToWorld(Player player, String worldName) {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return false;
        }
        return player.teleport(world.getSpawnLocation());
    }

    /**
     * Teleport player to a specific location
     */
    public boolean teleportToLocation(Player player, Location location) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        return player.teleport(location);
    }

    /**
     * Check if a world is a dungeon template world
     */
    public boolean isTemplateWorld(String worldName) {
        return worldName != null && worldName.startsWith(TEMPLATE_PREFIX);
    }

    /**
     * Check if a world is a dungeon instance world
     */
    public boolean isInstanceWorld(String worldName) {
        return worldName != null && worldName.startsWith(INSTANCE_PREFIX);
    }

    /**
     * Check if a world is any dungeon world
     */
    public boolean isDungeonWorld(String worldName) {
        return isTemplateWorld(worldName) || isInstanceWorld(worldName);
    }

    /**
     * Get dungeon ID from template world name
     */
    public String getDungeonIdFromTemplate(String worldName) {
        if (!isTemplateWorld(worldName)) {
            return null;
        }
        return worldName.substring(TEMPLATE_PREFIX.length());
    }

    /**
     * Get dungeon ID from instance world name
     */
    public String getDungeonIdFromInstance(String worldName) {
        if (!isInstanceWorld(worldName)) {
            return null;
        }
        // Format: dungeon_instance_XXXXXXXX_dungeonId
        String suffix = worldName.substring(INSTANCE_PREFIX.length());
        int underscoreIndex = suffix.indexOf('_');
        if (underscoreIndex > 0) {
            return suffix.substring(underscoreIndex + 1);
        }
        return null;
    }

    /**
     * Cleanup orphan instance worlds
     */
    public void cleanupOrphanInstances() {
        Set<String> toDelete = new HashSet<>();

        // Find all instance worlds
        for (World world : Bukkit.getWorlds()) {
            if (isInstanceWorld(world.getName())) {
                // Check if any players are in this world
                if (world.getPlayers().isEmpty()) {
                    toDelete.add(world.getName());
                }
            }
        }

        // Also check unloaded world folders
        File worldContainer = Bukkit.getWorldContainer();
        File[] folders = worldContainer.listFiles(File::isDirectory);
        if (folders != null) {
            for (File folder : folders) {
                if (folder.getName().startsWith(INSTANCE_PREFIX)) {
                    toDelete.add(folder.getName());
                }
            }
        }

        // Delete orphan instances
        for (String worldName : toDelete) {
            plugin.getLogger().info("Cleaning up orphan instance: " + worldName);
            deleteWorld(worldName);
        }

        if (!toDelete.isEmpty()) {
            plugin.getLogger().info("Cleaned up " + toDelete.size() + " orphan instances.");
        }
    }

    /**
     * Copy world folder
     */
    private void copyWorldFolder(Path source, Path target) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Path targetDir = target.resolve(source.relativize(dir));
                Files.createDirectories(targetDir);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                // Skip session.lock file
                if (file.getFileName().toString().equals("session.lock")) {
                    return FileVisitResult.CONTINUE;
                }
                Files.copy(file, target.resolve(source.relativize(file)), StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /**
     * Delete world folder recursively
     */
    private void deleteWorldFolder(File folder) {
        if (folder.isDirectory()) {
            File[] files = folder.listFiles();
            if (files != null) {
                for (File file : files) {
                    deleteWorldFolder(file);
                }
            }
        }
        folder.delete();
    }

    /**
     * Get template world name for a dungeon
     */
    public String getTemplateWorldName(String dungeonId) {
        return TEMPLATE_PREFIX + dungeonId;
    }

    /**
     * Get the world if loaded
     */
    public World getWorld(String worldName) {
        return Bukkit.getWorld(worldName);
    }
}
