package com.example.dungeon;

import com.example.dungeon.buff.BuffManager;
import com.example.dungeon.combat.KillTracker;
import com.example.dungeon.combat.MobSpawner;
import com.example.dungeon.combat.TimerTask;
import com.example.dungeon.command.DungeonCommand;
import com.example.dungeon.data.ConfigManager;
import com.example.dungeon.data.ConfigValidator;
import com.example.dungeon.data.MessageManager;
import com.example.dungeon.data.PlayerDataManager;
import com.example.dungeon.inventory.ItemPrepareManager;
import com.example.dungeon.listener.MobDeathListener;
import com.example.dungeon.listener.PlayerDeathListener;
import com.example.dungeon.listener.PlayerJoinListener;
import com.example.dungeon.listener.PlayerQuitListener;
import com.example.dungeon.listener.WorldChangeListener;
import com.example.dungeon.manager.DungeonManager;
import com.example.dungeon.manager.SessionManager;
import com.example.dungeon.manager.WorldManager;
import com.example.dungeon.prerequisite.PrerequisiteChecker;
import com.example.dungeon.prerequisite.ProgressTracker;
import com.example.dungeon.reward.RewardCalculator;
import com.example.dungeon.reward.RewardDispatcher;
import com.example.dungeon.teleport.LayerTeleporter;
import com.example.dungeon.world.VoidGenerator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * DungeonPlugin main class
 * Advanced dungeon challenge system for Minecraft
 */
public class DungeonPlugin extends JavaPlugin {

    private static DungeonPlugin instance;

    private ConfigManager configManager;
    private MessageManager messageManager;
    private PlayerDataManager playerDataManager;
    private DungeonManager dungeonManager;
    private SessionManager sessionManager;
    private WorldManager worldManager;

    // Phase 2: Combat system
    private MobSpawner mobSpawner;
    private KillTracker killTracker;
    private TimerTask timerTask;

    // Phase 2: Inventory and reward system
    private ItemPrepareManager itemPrepareManager;
    private RewardCalculator rewardCalculator;
    private RewardDispatcher rewardDispatcher;

    // Phase 3: Buff and progression system
    private BuffManager buffManager;
    private LayerTeleporter layerTeleporter;
    private PrerequisiteChecker prerequisiteChecker;
    private ProgressTracker progressTracker;

    @Override
    public void onEnable() {
        instance = this;

        // Check dependencies
        if (!checkDependencies()) {
            getLogger().severe("Missing required dependencies! Disabling plugin...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Initialize managers
        initializeManagers();

        // Register commands
        registerCommands();

        // Register listeners
        registerListeners();

        // Cleanup orphan instances on startup
        if (configManager.isCleanupOnStartup()) {
            worldManager.cleanupOrphanInstances();
        }

        getLogger().info("DungeonPlugin has been enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("Shutting down DungeonPlugin...");

        try {
            // Cancel all timers
            if (timerTask != null) {
                timerTask.cancelAllTimers();
                getLogger().info("All timers cancelled.");
            }
        } catch (Exception e) {
            getLogger().warning("Error cancelling timers: " + e.getMessage());
        }

        try {
            // Cleanup kill tracker
            if (killTracker != null) {
                killTracker.cleanupAll();
                getLogger().info("Kill tracker cleaned up.");
            }
        } catch (Exception e) {
            getLogger().warning("Error cleaning up kill tracker: " + e.getMessage());
        }

        try {
            // Clean up active sessions (this will save inventory snapshots via forceEndSession)
            if (sessionManager != null) {
                int sessionCount = sessionManager.getSessionCount();
                if (sessionCount > 0) {
                    getLogger().info("Cleaning up " + sessionCount + " active session(s)...");
                    sessionManager.cleanupAllSessions();
                }
            }
        } catch (Exception e) {
            getLogger().severe("Error cleaning up sessions: " + e.getMessage());
            e.printStackTrace();
        }

        try {
            // Cleanup item prepare manager (saves any remaining snapshots as backup)
            if (itemPrepareManager != null) {
                itemPrepareManager.shutdown();
                getLogger().info("Item prepare manager shutdown complete.");
            }
        } catch (Exception e) {
            getLogger().warning("Error shutting down item prepare manager: " + e.getMessage());
        }

        try {
            // Save all player data
            if (playerDataManager != null) {
                getLogger().info("Saving all player data...");
                playerDataManager.saveAll();
                getLogger().info("Player data saved.");
            }
        } catch (Exception e) {
            getLogger().severe("Error saving player data: " + e.getMessage());
            e.printStackTrace();
        }

        getLogger().info("DungeonPlugin has been disabled!");
    }

    /**
     * Check if required dependencies are present
     */
    private boolean checkDependencies() {
        // Check Multiverse-Core
        if (getServer().getPluginManager().getPlugin("Multiverse-Core") == null) {
            getLogger().severe("Multiverse-Core not found! This plugin requires Multiverse-Core to function.");
            return false;
        }
        getLogger().info("Found Multiverse-Core!");

        // Check optional dependencies
        if (getServer().getPluginManager().getPlugin("MythicMobs") != null) {
            getLogger().info("Found MythicMobs - custom mob support enabled.");
        }
        if (getServer().getPluginManager().getPlugin("Vault") != null) {
            getLogger().info("Found Vault - economy support enabled.");
        }

        return true;
    }

    /**
     * Initialize all manager instances
     */
    private void initializeManagers() {
        this.configManager = new ConfigManager(this);
        this.messageManager = new MessageManager(this);
        this.playerDataManager = new PlayerDataManager(this);
        this.worldManager = new WorldManager(this);
        this.dungeonManager = new DungeonManager(this);
        this.sessionManager = new SessionManager(this);

        // Phase 2: Combat system
        this.mobSpawner = new MobSpawner(this);
        this.killTracker = new KillTracker(this);
        this.timerTask = new TimerTask(this);

        // Phase 2: Inventory and reward system
        this.itemPrepareManager = new ItemPrepareManager(this);
        this.rewardCalculator = new RewardCalculator();
        this.rewardDispatcher = new RewardDispatcher(this);

        // Phase 3: Buff and progression system
        this.buffManager = new BuffManager();
        this.layerTeleporter = new LayerTeleporter(this);
        this.prerequisiteChecker = new PrerequisiteChecker(this);
        this.progressTracker = new ProgressTracker(this);

        getLogger().info("All managers initialized.");

        // Validate configuration
        ConfigValidator validator = new ConfigValidator(this);
        if (!validator.validateAllDungeons()) {
            getLogger().severe("Configuration validation failed! Please fix the errors above.");
            getLogger().severe("The plugin will continue to run, but some dungeons may not work correctly.");
        }

        // Validate prerequisites
        validatePrerequisites();
    }

    /**
     * Validate dungeon prerequisite configuration
     */
    private void validatePrerequisites() {
        List<String> errors = prerequisiteChecker.validatePrerequisites();
        if (!errors.isEmpty()) {
            getLogger().warning("Found prerequisite configuration errors:");
            for (String error : errors) {
                getLogger().warning("  - " + error);
            }
        }
    }

    /**
     * Register plugin commands
     */
    private void registerCommands() {
        DungeonCommand dungeonCommand = new DungeonCommand(this);
        getCommand("dungeon").setExecutor(dungeonCommand);
        getCommand("dungeon").setTabCompleter(dungeonCommand);
    }

    /**
     * Register event listeners
     */
    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new WorldChangeListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerJoinListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerQuitListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerDeathListener(this), this);
        getServer().getPluginManager().registerEvents(new MobDeathListener(this), this);
    }

    /**
     * Reload all configurations
     */
    public void reloadAllConfigs() {
        configManager.reload();
        messageManager.reload();
        dungeonManager.reloadDungeons();
    }

    // Getters

    public static DungeonPlugin getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public PlayerDataManager getPlayerDataManager() {
        return playerDataManager;
    }

    public DungeonManager getDungeonManager() {
        return dungeonManager;
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }

    public WorldManager getWorldManager() {
        return worldManager;
    }

    public MobSpawner getMobSpawner() {
        return mobSpawner;
    }

    public KillTracker getKillTracker() {
        return killTracker;
    }

    public TimerTask getTimerTask() {
        return timerTask;
    }

    public ItemPrepareManager getItemPrepareManager() {
        return itemPrepareManager;
    }

    public RewardCalculator getRewardCalculator() {
        return rewardCalculator;
    }

    public RewardDispatcher getRewardDispatcher() {
        return rewardDispatcher;
    }

    public BuffManager getBuffManager() {
        return buffManager;
    }

    public LayerTeleporter getLayerTeleporter() {
        return layerTeleporter;
    }

    public PrerequisiteChecker getPrerequisiteChecker() {
        return prerequisiteChecker;
    }

    public ProgressTracker getProgressTracker() {
        return progressTracker;
    }

    /**
     * Provides the default world generator for Multiverse integration.
     * This allows Multiverse to use our void generator when creating worlds.
     * Generator name format: "DungeonPlugin" or "DungeonPlugin:void"
     */
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        // Return void generator for any id (including null, empty, or "void")
        return new VoidGenerator();
    }
}
