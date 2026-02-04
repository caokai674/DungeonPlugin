package com.example.dungeon.command;

import com.example.dungeon.DungeonPlugin;
import com.example.dungeon.data.MessageManager;
import com.example.dungeon.data.models.BuffConfig;
import com.example.dungeon.data.models.Dungeon;
import com.example.dungeon.data.models.PlayerProgress;
import com.example.dungeon.manager.DungeonManager;
import com.example.dungeon.manager.SessionManager;
import com.example.dungeon.manager.WorldManager;
import com.example.dungeon.session.PlayerSession;
import com.example.dungeon.session.SessionState;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Main command handler for /dungeon command
 */
public class DungeonCommand implements CommandExecutor, TabCompleter {

    private final DungeonPlugin plugin;
    private final MessageManager msg;

    public DungeonCommand(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.msg = plugin.getMessageManager();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String subCommand = args[0].toLowerCase();

        return switch (subCommand) {
            case "create" -> handleCreate(sender, args);
            case "delete" -> handleDelete(sender, args);
            case "list" -> handleList(sender, args);
            case "tp" -> handleTp(sender, args);
            case "setborder" -> handleSetBorder(sender, args);
            case "setspawn" -> handleSetSpawn(sender, args);
            case "reload" -> handleReload(sender, args);
            case "info" -> handleInfo(sender, args);
            case "clearinstances" -> handleClearInstances(sender, args);
            case "enter" -> handleEnter(sender, args);
            case "leave" -> handleLeave(sender, args);
            case "buff" -> handleBuff(sender, args);
            case "stats" -> handleStats(sender, args);
            case "help" -> {
                sendHelp(sender);
                yield true;
            }
            default -> {
                sender.sendMessage(msg.getWithPrefix("general.unknown_command"));
                yield true;
            }
        };
    }

    /**
     * Send help message
     */
    private void sendHelp(CommandSender sender) {
        sender.sendMessage(MessageManager.colorize("&6=== 地下城插件帮助 ==="));
        sender.sendMessage(MessageManager.colorize("&e/dungeon list &7- 查看地下城列表"));
        sender.sendMessage(MessageManager.colorize("&e/dungeon enter <id> [槽位...] &7- 进入地下城"));
        sender.sendMessage(MessageManager.colorize("&e/dungeon buff <1|2|3> &7- 选择增益效果"));
        sender.sendMessage(MessageManager.colorize("&e/dungeon leave &7- 离开地下城"));
        sender.sendMessage(MessageManager.colorize("&e/dungeon stats &7- 查看挑战统计"));

        if (sender.hasPermission("dungeon.admin")) {
            sender.sendMessage(MessageManager.colorize("&c--- 管理员命令 ---"));
            sender.sendMessage(MessageManager.colorize("&e/dungeon create <id> <世界名> &7- 创建地下城"));
            sender.sendMessage(MessageManager.colorize("&e/dungeon delete <id> &7- 删除地下城"));
            sender.sendMessage(MessageManager.colorize("&e/dungeon tp <id> &7- 传送到模板世界"));
            sender.sendMessage(MessageManager.colorize("&e/dungeon setborder <id> <大小> &7- 设置边界"));
            sender.sendMessage(MessageManager.colorize("&e/dungeon setspawn <id> &7- 设置出生点"));
            sender.sendMessage(MessageManager.colorize("&e/dungeon info <id> &7- 查看地下城信息"));
            sender.sendMessage(MessageManager.colorize("&e/dungeon reload &7- 重载配置"));
            sender.sendMessage(MessageManager.colorize("&e/dungeon clearinstances &7- 清理孤立副本"));
        }
    }

    // ==================== Admin Commands ====================

    /**
     * Handle /dungeon create <id> <worldName>
     */
    private boolean handleCreate(CommandSender sender, String[] args) {
        if (!sender.hasPermission("dungeon.manage")) {
            sender.sendMessage(msg.getWithPrefix("general.no_permission"));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(MessageManager.colorize("&c用法: /dungeon create <id> <世界名>"));
            return true;
        }

        String id = args[1].toLowerCase();
        String worldName = args[2].toLowerCase();

        DungeonManager dm = plugin.getDungeonManager();
        WorldManager wm = plugin.getWorldManager();

        // Check if already exists
        if (dm.exists(id)) {
            sender.sendMessage(msg.getWithPrefix("dungeon.already_exists", "dungeon", id));
            return true;
        }

        // Create dungeon config
        if (!dm.createDungeon(id, worldName)) {
            sender.sendMessage(MessageManager.colorize("&c创建地下城配置失败！"));
            return true;
        }

        // Create template world
        sender.sendMessage(MessageManager.colorize("&e正在创建模板世界..."));

        if (wm.createTemplateWorld(worldName)) {
            sender.sendMessage(msg.getWithPrefix("dungeon.created", "dungeon", id));
            sender.sendMessage(MessageManager.colorize("&7模板世界: &e" + wm.getTemplateWorldName(worldName)));
            sender.sendMessage(MessageManager.colorize("&7请使用 /dungeon tp " + id + " 前往建筑"));
        } else {
            sender.sendMessage(MessageManager.colorize("&c创建模板世界失败！请检查控制台日志。"));
        }

        return true;
    }

    /**
     * Handle /dungeon delete <id>
     */
    private boolean handleDelete(CommandSender sender, String[] args) {
        if (!sender.hasPermission("dungeon.manage")) {
            sender.sendMessage(msg.getWithPrefix("general.no_permission"));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(MessageManager.colorize("&c用法: /dungeon delete <id>"));
            return true;
        }

        String id = args[1].toLowerCase();
        DungeonManager dm = plugin.getDungeonManager();
        WorldManager wm = plugin.getWorldManager();

        Dungeon dungeon = dm.getDungeon(id);
        if (dungeon == null) {
            sender.sendMessage(msg.getWithPrefix("dungeon.not_found", "dungeon", id));
            return true;
        }

        // Delete template world
        wm.deleteTemplateWorld(dungeon.getWorldName());

        // Delete dungeon config
        dm.deleteDungeon(id);

        sender.sendMessage(msg.getWithPrefix("dungeon.deleted", "dungeon", id));
        return true;
    }

    /**
     * Handle /dungeon list
     */
    private boolean handleList(CommandSender sender, String[] args) {
        DungeonManager dm = plugin.getDungeonManager();

        sender.sendMessage(msg.get("dungeon.list_header"));

        if (dm.getDungeonIds().isEmpty()) {
            sender.sendMessage(msg.get("dungeon.list_empty"));
            return true;
        }

        for (Dungeon dungeon : dm.getAllDungeons()) {
            String status;
            if (sender instanceof Player player) {
                // Check unlock status for players
                PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);
                if (dungeon.getPrerequisite() == null || progress.hasCompleted(dungeon.getPrerequisite())) {
                    status = progress.hasCompleted(dungeon.getId()) ? "&a已通关" : "&e可挑战";
                } else {
                    status = "&c未解锁";
                }
            } else {
                status = "&7-";
            }

            sender.sendMessage(msg.get("dungeon.list_item",
                    "dungeon", MessageManager.colorize(dungeon.getDisplayName()),
                    "status", MessageManager.colorize(status)));
        }

        return true;
    }

    /**
     * Handle /dungeon tp <id>
     */
    private boolean handleTp(CommandSender sender, String[] args) {
        if (!sender.hasPermission("dungeon.manage")) {
            sender.sendMessage(msg.getWithPrefix("general.no_permission"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(msg.getWithPrefix("general.player_only"));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(MessageManager.colorize("&c用法: /dungeon tp <id>"));
            return true;
        }

        String id = args[1].toLowerCase();
        Dungeon dungeon = plugin.getDungeonManager().getDungeon(id);

        if (dungeon == null) {
            sender.sendMessage(msg.getWithPrefix("dungeon.not_found", "dungeon", id));
            return true;
        }

        String worldName = plugin.getWorldManager().getTemplateWorldName(dungeon.getWorldName());
        World world = Bukkit.getWorld(worldName);

        if (world == null) {
            sender.sendMessage(MessageManager.colorize("&c模板世界未加载！"));
            return true;
        }

        player.teleport(world.getSpawnLocation());
        sender.sendMessage(msg.getWithPrefix("admin.teleported", "dungeon", id));

        return true;
    }

    /**
     * Handle /dungeon setborder <id> <size>
     */
    private boolean handleSetBorder(CommandSender sender, String[] args) {
        if (!sender.hasPermission("dungeon.manage")) {
            sender.sendMessage(msg.getWithPrefix("general.no_permission"));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(MessageManager.colorize("&c用法: /dungeon setborder <id> <大小>"));
            return true;
        }

        String id = args[1].toLowerCase();
        int size;

        try {
            size = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            sender.sendMessage(MessageManager.colorize("&c无效的大小！"));
            return true;
        }

        Dungeon dungeon = plugin.getDungeonManager().getDungeon(id);
        if (dungeon == null) {
            sender.sendMessage(msg.getWithPrefix("dungeon.not_found", "dungeon", id));
            return true;
        }

        // Update config
        plugin.getDungeonManager().updateBorderSize(id, size);

        // Update world border
        String worldName = plugin.getWorldManager().getTemplateWorldName(dungeon.getWorldName());
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            plugin.getWorldManager().setWorldBorder(world, size);
        }

        sender.sendMessage(msg.getWithPrefix("dungeon.border_set", "size", String.valueOf(size)));
        return true;
    }

    /**
     * Handle /dungeon setspawn <id> [layer]
     */
    private boolean handleSetSpawn(CommandSender sender, String[] args) {
        if (!sender.hasPermission("dungeon.manage")) {
            sender.sendMessage(msg.getWithPrefix("general.no_permission"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(msg.getWithPrefix("general.player_only"));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(MessageManager.colorize("&c用法: /dungeon setspawn <id> [upper|lower]"));
            return true;
        }

        String id = args[1].toLowerCase();
        Dungeon dungeon = plugin.getDungeonManager().getDungeon(id);

        if (dungeon == null) {
            sender.sendMessage(msg.getWithPrefix("dungeon.not_found", "dungeon", id));
            return true;
        }

        Location loc = player.getLocation();
        String locationStr = String.format("%.2f,%.2f,%.2f,%.2f,%.2f",
                loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());

        // TODO: Handle layer-specific spawn points
        plugin.getDungeonManager().updateSpawnLocation(id, locationStr);

        // Also set world spawn
        World world = player.getWorld();
        world.setSpawnLocation(loc);

        sender.sendMessage(msg.getWithPrefix("dungeon.spawn_set"));
        return true;
    }

    /**
     * Handle /dungeon reload
     */
    private boolean handleReload(CommandSender sender, String[] args) {
        if (!sender.hasPermission("dungeon.reload")) {
            sender.sendMessage(msg.getWithPrefix("general.no_permission"));
            return true;
        }

        try {
            plugin.reloadAllConfigs();
            sender.sendMessage(msg.getWithPrefix("general.reload_success"));
        } catch (Exception e) {
            sender.sendMessage(msg.getWithPrefix("general.reload_fail"));
            plugin.getLogger().severe("Config reload failed: " + e.getMessage());
        }

        return true;
    }

    /**
     * Handle /dungeon info <id>
     */
    private boolean handleInfo(CommandSender sender, String[] args) {
        if (!sender.hasPermission("dungeon.manage")) {
            sender.sendMessage(msg.getWithPrefix("general.no_permission"));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(MessageManager.colorize("&c用法: /dungeon info <id>"));
            return true;
        }

        String id = args[1].toLowerCase();
        Dungeon dungeon = plugin.getDungeonManager().getDungeon(id);

        if (dungeon == null) {
            sender.sendMessage(msg.getWithPrefix("dungeon.not_found", "dungeon", id));
            return true;
        }

        sender.sendMessage(msg.get("admin.info_header", "dungeon", id));
        sender.sendMessage(msg.get("admin.info_world", "world", dungeon.getWorldName()));
        sender.sendMessage(msg.get("admin.info_border", "size", String.valueOf(dungeon.getBorderSize())));
        sender.sendMessage(msg.get("admin.info_time", "time", String.valueOf(dungeon.getTimeLimit())));
        sender.sendMessage(msg.get("admin.info_slots", "slots", String.valueOf(dungeon.getInventorySlots())));
        sender.sendMessage(msg.get("admin.info_layers", "enabled", dungeon.isLayersEnabled() ? "是" : "否"));
        sender.sendMessage(msg.get("admin.info_prerequisite", "prerequisite",
                dungeon.getPrerequisite() == null ? "无" : dungeon.getPrerequisite()));

        return true;
    }

    /**
     * Handle /dungeon clearinstances
     */
    private boolean handleClearInstances(CommandSender sender, String[] args) {
        if (!sender.hasPermission("dungeon.manage")) {
            sender.sendMessage(msg.getWithPrefix("general.no_permission"));
            return true;
        }

        plugin.getWorldManager().cleanupOrphanInstances();
        sender.sendMessage(msg.getWithPrefix("admin.instances_cleared", "count", "N/A"));
        return true;
    }

    // ==================== Player Commands ====================

    /**
     * Handle /dungeon enter <id> [slots...]
     */
    private boolean handleEnter(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(msg.getWithPrefix("general.player_only"));
            return true;
        }

        if (!sender.hasPermission("dungeon.enter")) {
            sender.sendMessage(msg.getWithPrefix("general.no_permission"));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(MessageManager.colorize("&c用法: /dungeon enter <id> [槽位...]"));
            return true;
        }

        SessionManager sm = plugin.getSessionManager();

        // Check if already in dungeon
        if (sm.hasSession(player)) {
            sender.sendMessage(msg.getWithPrefix("session.already_in"));
            return true;
        }

        String id = args[1].toLowerCase();
        Dungeon dungeon = plugin.getDungeonManager().getDungeon(id);

        if (dungeon == null) {
            sender.sendMessage(msg.getWithPrefix("dungeon.not_found", "dungeon", id));
            return true;
        }

        // Check prerequisite
        if (!plugin.getPrerequisiteChecker().canEnterDungeon(player, dungeon)) {
            String prerequisite = dungeon.getPrerequisite();
            sender.sendMessage(msg.getWithPrefix("session.locked", "prerequisite", prerequisite));
            sender.sendMessage(plugin.getPrerequisiteChecker().getPrerequisiteMessage(dungeon));
            return true;
        }

        // Check cooldown
        PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);
        long cooldown = progress.getRemainingCooldown(id, plugin.getConfigManager().getFailCooldown());
        if (cooldown > 0 && plugin.getConfigManager().isFailPenaltyEnabled()) {
            sender.sendMessage(msg.getWithPrefix("session.cooldown", "time", String.valueOf(cooldown)));
            return true;
        }

        // Parse slots
        int[] slots = new int[0];
        if (args.length > 2) {
            List<Integer> slotList = new ArrayList<>();
            for (int i = 2; i < args.length; i++) {
                try {
                    int slot = Integer.parseInt(args[i]);
                    if (slot >= 0 && slot <= 40) {
                        slotList.add(slot);
                    } else {
                        sender.sendMessage(msg.getWithPrefix("inventory.invalid_slot", "slot", args[i]));
                        return true;
                    }
                } catch (NumberFormatException e) {
                    sender.sendMessage(msg.getWithPrefix("inventory.invalid_slot", "slot", args[i]));
                    return true;
                }
            }

            // Check slot limit
            if (slotList.size() > dungeon.getInventorySlots()) {
                sender.sendMessage(msg.getWithPrefix("inventory.slots_exceeded",
                        "max", String.valueOf(dungeon.getInventorySlots())));
                return true;
            }

            slots = slotList.stream().mapToInt(Integer::intValue).toArray();
        }

        // Start entering process
        sender.sendMessage(msg.getWithPrefix("session.entering", "dungeon", dungeon.getDisplayName()));
        sender.sendMessage(msg.getWithPrefix("session.loading"));

        // Create session
        PlayerSession session = sm.startSession(player, dungeon, slots);
        if (session == null) {
            sender.sendMessage(MessageManager.colorize("&c创建会话失败！"));
            return true;
        }

        // Create instance world async
        final int[] finalSlots = slots;
        plugin.getWorldManager().createInstanceWorld(id, player.getUniqueId())
                .thenAccept(world -> {
                    if (world == null) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            sm.forceEndSession(player.getUniqueId());
                            player.sendMessage(msg.getWithPrefix("session.load_failed"));
                        });
                        return;
                    }

                    Bukkit.getScheduler().runTask(plugin, () -> {
                        // Set instance world name
                        session.setInstanceWorldName(world.getName());

                        // Save and prepare inventory using ItemPrepareManager
                        plugin.getItemPrepareManager().prepareInventory(player, finalSlots);

                        // Teleport to dungeon
                        Location spawnLoc = dungeon.getSpawnLocationAsLocation(world);
                        player.teleport(spawnLoc);

                        // Set adventure mode with delay to avoid Multiverse override
                        final SessionManager finalSm = sm;
                        Bukkit.getScheduler().runTaskLater(plugin, () -> {
                            if (player.isOnline() && finalSm.hasSession(player)) {
                                player.setGameMode(org.bukkit.GameMode.ADVENTURE);
                            }
                        }, 5L);

                        // Update state to selecting
                        session.setState(SessionState.SELECTING);

                        // Send buff selection prompt
                        player.sendMessage(msg.getWithPrefix("session.entered", "dungeon", dungeon.getDisplayName()));
                        sendBuffSelection(player, dungeon);
                    });
                });

        return true;
    }

    /**
     * Send buff selection prompt
     */
    private void sendBuffSelection(Player player, Dungeon dungeon) {
        player.sendMessage(msg.get("buff.select_prompt"));

        List<BuffConfig> buffs = dungeon.getBuffs();
        for (int i = 0; i < buffs.size() && i < 3; i++) {
            BuffConfig buff = buffs.get(i);
            player.sendMessage(msg.get("buff.buff_option",
                    "number", String.valueOf(i + 1),
                    "name", MessageManager.colorize(buff.getDisplayName()),
                    "description", buff.getDescription() != null ? buff.getDescription() : ""));
        }
    }

    /**
     * Handle /dungeon leave
     */
    private boolean handleLeave(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(msg.getWithPrefix("general.player_only"));
            return true;
        }

        SessionManager sm = plugin.getSessionManager();
        PlayerSession session = sm.getSession(player);

        if (session == null) {
            sender.sendMessage(msg.getWithPrefix("session.not_in"));
            return true;
        }

        sender.sendMessage(msg.getWithPrefix("session.leaving"));

        // End session as failed (this will handle inventory restoration)
        sm.endSession(player, false);

        sender.sendMessage(msg.getWithPrefix("session.left"));

        return true;
    }

    /**
     * Handle /dungeon buff <1|2|3>
     */
    private boolean handleBuff(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(msg.getWithPrefix("general.player_only"));
            return true;
        }

        SessionManager sm = plugin.getSessionManager();
        PlayerSession session = sm.getSession(player);

        if (session == null || session.getState() != SessionState.SELECTING) {
            sender.sendMessage(msg.getWithPrefix("buff.not_in_selection"));
            return true;
        }

        if (session.getSelectedBuff() != null) {
            sender.sendMessage(msg.getWithPrefix("buff.already_selected"));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(MessageManager.colorize("&c用法: /dungeon buff <1|2|3>"));
            return true;
        }

        int selection;
        try {
            selection = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(msg.getWithPrefix("buff.invalid_selection"));
            return true;
        }

        List<BuffConfig> buffs = session.getDungeon().getBuffs();
        if (selection < 1 || selection > buffs.size()) {
            sender.sendMessage(msg.getWithPrefix("buff.invalid_selection"));
            return true;
        }

        BuffConfig selectedBuff = buffs.get(selection - 1);
        session.setSelectedBuff(selectedBuff);

        sender.sendMessage(msg.getWithPrefix("buff.selected",
                "buff", MessageManager.colorize(selectedBuff.getDisplayName())));

        // Apply buff and start challenge
        startChallenge(player, session);

        return true;
    }

    /**
     * Start the actual challenge after buff selection
     */
    private void startChallenge(Player player, PlayerSession session) {
        // Apply buff effect using BuffManager
        BuffConfig buff = session.getSelectedBuff();
        if (buff != null) {
            plugin.getBuffManager().applyBuff(player, buff);
        }

        // Update state
        session.setState(SessionState.FIGHTING);

        // Create dungeon instance for tracking
        var dungeonInstance = new com.example.dungeon.session.DungeonInstance(
                session.getInstanceWorldName(),
                session.getDungeon(),
                player.getUniqueId()
        );
        dungeonInstance.setState(com.example.dungeon.session.DungeonInstance.InstanceState.ACTIVE);

        // CRITICAL: Save instance to session
        session.setDungeonInstance(dungeonInstance);

        // Register instance with kill tracker
        plugin.getKillTracker().registerInstance(dungeonInstance);

        // Spawn monsters
        player.sendMessage(msg.getWithPrefix("combat.spawning"));

        int spawnDelay = plugin.getConfigManager().getSpawnDelay();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            int spawned = plugin.getMobSpawner().spawnMonstersForLayer(dungeonInstance);
            session.setMonstersRemaining(spawned);

            if (spawned > 0) {
                player.sendMessage(msg.getWithPrefix("combat.monsters_spawned",
                        "count", String.valueOf(spawned)));
            } else {
                // No monsters configured - auto complete
                player.sendMessage(msg.getWithPrefix("combat.no_monsters"));
                plugin.getSessionManager().endSession(player, true);
                return;
            }

            // Start timer
            player.sendMessage(msg.getWithPrefix("timer.started",
                    "time", String.valueOf(session.getDungeon().getTimeLimit())));
            plugin.getTimerTask().startTimer(player, session);
        }, spawnDelay);
    }

    /**
     * Handle /dungeon stats
     */
    private boolean handleStats(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(msg.getWithPrefix("general.player_only"));
            return true;
        }

        PlayerProgress progress = plugin.getPlayerDataManager().getProgress(player);

        sender.sendMessage(msg.get("stats.header"));

        if (progress.getCompletedDungeons().isEmpty()) {
            sender.sendMessage(msg.get("stats.no_records"));
            return true;
        }

        for (var record : progress.getCompletedDungeons()) {
            Dungeon dungeon = plugin.getDungeonManager().getDungeon(record.getDungeonId());
            String displayName = dungeon != null ?
                    MessageManager.colorize(dungeon.getDisplayName()) : record.getDungeonId();

            sender.sendMessage(msg.get("stats.dungeon_stats",
                    "dungeon", displayName,
                    "grade", record.getBestGrade(),
                    "time", String.valueOf(record.getBestTime()),
                    "clears", String.valueOf(record.getTotalClears())));
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            // Sub-commands
            List<String> subCommands = new ArrayList<>(Arrays.asList(
                    "list", "enter", "leave", "buff", "stats", "help"));

            if (sender.hasPermission("dungeon.admin")) {
                subCommands.addAll(Arrays.asList(
                        "create", "delete", "tp", "setborder", "setspawn", "reload", "info", "clearinstances"));
            }

            String prefix = args[0].toLowerCase();
            completions.addAll(subCommands.stream()
                    .filter(s -> s.startsWith(prefix))
                    .collect(Collectors.toList()));
        } else if (args.length == 2) {
            String subCommand = args[0].toLowerCase();

            if (subCommand.equals("enter") || subCommand.equals("delete") ||
                    subCommand.equals("tp") || subCommand.equals("setborder") ||
                    subCommand.equals("setspawn") || subCommand.equals("info")) {
                // Dungeon IDs
                String prefix = args[1].toLowerCase();
                completions.addAll(plugin.getDungeonManager().getDungeonIds().stream()
                        .filter(s -> s.startsWith(prefix))
                        .collect(Collectors.toList()));
            } else if (subCommand.equals("buff")) {
                completions.addAll(Arrays.asList("1", "2", "3"));
            }
        } else if (args.length >= 3 && args[0].equalsIgnoreCase("enter")) {
            // Slot numbers
            for (int i = 0; i <= 8; i++) {
                completions.add(String.valueOf(i));
            }
        }

        return completions;
    }
}
