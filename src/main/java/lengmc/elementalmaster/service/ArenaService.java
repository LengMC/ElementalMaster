package lengmc.elementalmaster.service;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ArenaService {
    private final JavaPlugin plugin;
    private final ElementService elementService;
    private final EnergyOrbService energyOrbService;
    private final File arenaFile;
    private final Map<String, Arena> arenas = new HashMap<>();
    private final Map<String, ArenaSession> sessions = new HashMap<>();
    private final Map<UUID, String> playerArena = new HashMap<>();

    public ArenaService(JavaPlugin plugin, ElementService elementService, EnergyOrbService energyOrbService) {
        this.plugin = plugin;
        this.elementService = elementService;
        this.energyOrbService = energyOrbService;
        arenaFile = new File(plugin.getDataFolder(), "arenas.yml");
        load();
        startOrbSpawner();
    }

    public boolean createArena(Player creator, String name, int radius) {
        if (name.isBlank()) {
            creator.sendMessage(ChatColor.RED + "竞技场名称不能为空。");
            return false;
        }
        String key = key(name);
        Arena arena = new Arena(name, creator.getWorld().getName(), creator.getLocation().clone(), Math.max(12, radius));
        arenas.put(key, arena);
        sessions.remove(key);
        drawArena(arena);
        save();
        creator.sendMessage(ChatColor.GREEN + "已在原版地形上划出竞技场 " + name + "，半径 " + arena.radius() + " 格。");
        creator.sendMessage(ChatColor.GRAY + "玩家可使用 /element join arena " + name + " 加入，或管理员使用 /elementadmin arena start " + name + " 开始。先到 " + targetScore() + " 分获胜。");
        return true;
    }

    public boolean deleteArena(String name) {
        String key = key(name);
        ArenaSession session = sessions.get(key);
        if (session != null && session.running()) {
            return false;
        }
        arenas.remove(key);
        sessions.remove(key);
        save();
        return true;
    }

    public List<String> arenaNames() {
        return arenas.values().stream().map(Arena::name).sorted().toList();
    }

    public String describeArena(String name) {
        Arena arena = arenas.get(key(name));
        if (arena == null) {
            return null;
        }
        ArenaSession session = sessions.get(key(name));
        int players = session == null ? 0 : session.players().size();
        String state = session == null ? "空闲" : session.running() ? "进行中" : "等待中";
        return ChatColor.YELLOW + arena.name() + ChatColor.GRAY + " 世界:" + arena.worldName() + " 中心:" + arena.center().getBlockX() + "," + arena.center().getBlockZ() + " 半径:" + arena.radius() + " 状态:" + state + " 玩家:" + players;
    }

    public boolean join(Player player, String requestedArena) {
        if (!elementService.data(player).hasElement()) {
            player.sendMessage(ChatColor.RED + "先使用 /element choose <火|水|土|风> 选择元素。");
            return false;
        }
        if (playerArena.containsKey(player.getUniqueId())) {
            player.sendMessage(ChatColor.YELLOW + "你已经在竞技场中，使用 /element leave 离开。");
            return false;
        }
        Arena arena = pickArena(requestedArena);
        if (arena == null) {
            player.sendMessage(ChatColor.RED + "没有可用竞技场。管理员可站在原版地图里使用 /elementadmin arena create 默认 35 创建。 ");
            return false;
        }
        String arenaKey = key(arena.name());
        ArenaSession session = sessions.computeIfAbsent(arenaKey, ignored -> new ArenaSession(arena));
        if (session.running()) {
            player.sendMessage(ChatColor.RED + "该竞技场正在战斗中，请稍后再加入。");
            return false;
        }
        if (session.players().size() >= maxPlayers()) {
            player.sendMessage(ChatColor.RED + "该竞技场人数已满。");
            return false;
        }
        session.players().add(player.getUniqueId());
        session.scores().put(player.getUniqueId(), 0);
        session.streaks().put(player.getUniqueId(), 0);
        playerArena.put(player.getUniqueId(), arenaKey);
        player.teleport(randomSpawn(arena));
        elementService.restoreEnergyToMax(player);
        broadcast(session, ChatColor.AQUA + player.getName() + " 加入元素竞技场（" + session.players().size() + "/" + maxPlayers() + "）。");
        player.sendMessage(ChatColor.GRAY + "右键元素法器释放技能，击杀得分，先到 " + targetScore() + " 分获胜。能量球会随机刷新。");
        if (session.players().size() >= autoStartPlayers()) {
            start(arena.name());
        }
        return true;
    }

    public boolean start(String name) {
        Arena arena = pickArena(name);
        if (arena == null) {
            return false;
        }
        String arenaKey = key(arena.name());
        ArenaSession session = sessions.get(arenaKey);
        if (session == null || session.players().size() < 2) {
            return false;
        }
        if (session.running()) {
            return true;
        }
        session.running(true);
        for (UUID uuid : new ArrayList<>(session.players())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                removePlayer(session, uuid);
                continue;
            }
            player.teleport(randomSpawn(arena));
            player.setHealth(Math.min(player.getHealthScale(), 20.0));
            elementService.restoreEnergyToMax(player);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.6f);
        }
        broadcast(session, ChatColor.GOLD + "元素竞技场开始！先获得 " + targetScore() + " 分的玩家胜利。克制循环：火>风>土>水>火。");
        return true;
    }

    public boolean leave(Player player, boolean message) {
        String arenaKey = playerArena.get(player.getUniqueId());
        if (arenaKey == null) {
            if (message) {
                player.sendMessage(ChatColor.YELLOW + "你当前没有加入竞技场。");
            }
            return false;
        }
        ArenaSession session = sessions.get(arenaKey);
        if (session != null) {
            removePlayer(session, player.getUniqueId());
            player.teleport(session.arena().center());
            broadcast(session, ChatColor.YELLOW + player.getName() + " 离开了竞技场。");
            if (session.running() && session.players().size() < 2) {
                end(session, null, ChatColor.YELLOW + "人数不足，竞技场结束。");
            }
        }
        if (message) {
            player.sendMessage(ChatColor.GREEN + "已离开竞技场。");
        }
        return true;
    }

    public void handleQuit(Player player) {
        leave(player, false);
    }

    public void handleDeath(Player victim, Player killer) {
        ArenaSession session = session(victim);
        if (session == null || !session.running()) {
            return;
        }
        UUID victimId = victim.getUniqueId();
        session.streaks().put(victimId, 0);
        if (killer == null || !session.players().contains(killer.getUniqueId()) || killer.equals(victim)) {
            broadcast(session, ChatColor.GRAY + victim.getName() + " 倒下了。 ");
            return;
        }
        UUID killerId = killer.getUniqueId();
        int score = session.scores().merge(killerId, 1, Integer::sum);
        int streak = session.streaks().merge(killerId, 1, Integer::sum);
        elementService.restoreEnergy(killer, plugin.getConfig().getInt("element.kill-restore.player", 30));
        if (streak > 0 && streak % plugin.getConfig().getInt("arena.rage-kill-streak", 3) == 0) {
            elementService.grantRage(killer, plugin.getConfig().getInt("element.rage.duration-seconds", 10));
        }
        broadcast(session, ChatColor.RED + killer.getName() + ChatColor.GRAY + " 击败 " + ChatColor.WHITE + victim.getName() + ChatColor.GRAY + "，比分 " + score + "/" + targetScore() + "。");
        if (score >= targetScore()) {
            end(session, killer, ChatColor.GOLD + killer.getName() + " 赢得了元素竞技场！");
        }
    }

    public void handleRespawn(PlayerRespawnEvent event) {
        ArenaSession session = session(event.getPlayer());
        if (session == null || !session.running()) {
            return;
        }
        event.setRespawnLocation(randomSpawn(session.arena()));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            event.getPlayer().setHealth(20.0);
            elementService.restoreEnergyToMax(event.getPlayer());
        }, 1L);
    }

    public void handleMove(Player player) {
        ArenaSession session = session(player);
        if (session == null) {
            return;
        }
        Arena arena = session.arena();
        if (!sameWorld(player.getWorld(), arena) || Math.abs(player.getLocation().getX() - arena.center().getX()) > arena.radius() + 2 || Math.abs(player.getLocation().getZ() - arena.center().getZ()) > arena.radius() + 2) {
            player.teleport(randomSpawn(arena));
            player.sendActionBar(ChatColor.RED + "已返回竞技场边界内");
        }
    }

    public boolean isInArena(Player player) {
        return playerArena.containsKey(player.getUniqueId());
    }

    public boolean canDamage(Player attacker, Player victim) {
        ArenaSession attackerSession = session(attacker);
        ArenaSession victimSession = session(victim);
        if (attackerSession == null && victimSession == null) {
            return true;
        }
        return attackerSession != null && attackerSession == victimSession && attackerSession.running();
    }

    private void end(ArenaSession session, Player winner, String message) {
        broadcast(session, message);
        if (winner != null) {
            elementService.addWin(winner);
        }
        for (UUID uuid : new ArrayList<>(session.players())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.teleport(session.arena().center());
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
                elementService.restoreEnergyToMax(player);
            }
            removePlayer(session, uuid);
        }
        sessions.remove(key(session.arena().name()));
    }

    private void removePlayer(ArenaSession session, UUID uuid) {
        session.players().remove(uuid);
        session.scores().remove(uuid);
        session.streaks().remove(uuid);
        playerArena.remove(uuid);
    }

    private ArenaSession session(Player player) {
        String arenaKey = playerArena.get(player.getUniqueId());
        return arenaKey == null ? null : sessions.get(arenaKey);
    }

    private Arena pickArena(String requestedArena) {
        if (arenas.isEmpty()) {
            return null;
        }
        if (requestedArena != null && !requestedArena.isBlank()) {
            return arenas.get(key(requestedArena));
        }
        return arenas.values().iterator().next();
    }

    private Location randomSpawn(Arena arena) {
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return arena.center();
        }
        int margin = Math.max(4, arena.radius() - 4);
        int x = arena.center().getBlockX() + ThreadLocalRandom.current().nextInt(-margin, margin + 1);
        int z = arena.center().getBlockZ() + ThreadLocalRandom.current().nextInt(-margin, margin + 1);
        int y = world.getHighestBlockYAt(x, z) + 1;
        return new Location(world, x + 0.5, y, z + 0.5, ThreadLocalRandom.current().nextInt(360), 0);
    }

    private void drawArena(Arena arena) {
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return;
        }
        int[][] corners = {
                {arena.center().getBlockX() - arena.radius(), arena.center().getBlockZ() - arena.radius()},
                {arena.center().getBlockX() - arena.radius(), arena.center().getBlockZ() + arena.radius()},
                {arena.center().getBlockX() + arena.radius(), arena.center().getBlockZ() - arena.radius()},
                {arena.center().getBlockX() + arena.radius(), arena.center().getBlockZ() + arena.radius()}
        };
        for (int[] corner : corners) {
            int y = world.getHighestBlockYAt(corner[0], corner[1]) + 1;
            for (int height = 0; height < 4; height++) {
                Block block = world.getBlockAt(corner[0], y + height, corner[1]);
                if (block.getType().isAir()) {
                    block.setType(height == 0 ? Material.GLOWSTONE : Material.RED_STAINED_GLASS);
                }
            }
        }
    }

    private void startOrbSpawner() {
        int interval = Math.max(5, plugin.getConfig().getInt("arena.orb-spawn-interval-seconds", 12)) * 20;
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (ArenaSession session : sessions.values()) {
                if (!session.running() || session.players().isEmpty()) {
                    continue;
                }
                energyOrbService.spawn(randomSpawn(session.arena()), plugin.getConfig().getInt("arena.orb-restore", 50));
            }
        }, interval, interval);
    }

    private void broadcast(ArenaSession session, String message) {
        for (UUID uuid : session.players()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.sendMessage(message);
            }
        }
    }

    private boolean sameWorld(World world, Arena arena) {
        return world != null && world.getName().equals(arena.worldName());
    }

    private int targetScore() {
        return plugin.getConfig().getInt("arena.target-score", 10);
    }

    private int maxPlayers() {
        return plugin.getConfig().getInt("arena.max-players", 8);
    }

    private int autoStartPlayers() {
        return plugin.getConfig().getInt("arena.auto-start-min-players", 2);
    }

    private String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private void load() {
        if (!arenaFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(arenaFile);
        ConfigurationSection section = yaml.getConfigurationSection("arenas");
        if (section == null) {
            return;
        }
        for (String name : section.getKeys(false)) {
            World world = Bukkit.getWorld(section.getString(name + ".world", "world"));
            if (world == null) {
                continue;
            }
            double x = section.getDouble(name + ".x");
            double y = section.getDouble(name + ".y");
            double z = section.getDouble(name + ".z");
            int radius = section.getInt(name + ".radius", 35);
            Arena arena = new Arena(name, world.getName(), new Location(world, x, y, z), radius);
            arenas.put(key(name), arena);
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Arena arena : arenas.values()) {
            String path = "arenas." + arena.name();
            yaml.set(path + ".world", arena.worldName());
            yaml.set(path + ".x", arena.center().getX());
            yaml.set(path + ".y", arena.center().getY());
            yaml.set(path + ".z", arena.center().getZ());
            yaml.set(path + ".radius", arena.radius());
        }
        try {
            yaml.save(arenaFile);
        } catch (IOException exception) {
            plugin.getLogger().warning("保存竞技场失败: " + exception.getMessage());
        }
    }

    public record Arena(String name, String worldName, Location center, int radius) {
    }

    private static final class ArenaSession {
        private final Arena arena;
        private final Set<UUID> players = new HashSet<>();
        private final Map<UUID, Integer> scores = new HashMap<>();
        private final Map<UUID, Integer> streaks = new HashMap<>();
        private boolean running;

        private ArenaSession(Arena arena) {
            this.arena = arena;
        }

        private Arena arena() {
            return arena;
        }

        private Set<UUID> players() {
            return players;
        }

        private Map<UUID, Integer> scores() {
            return scores;
        }

        private Map<UUID, Integer> streaks() {
            return streaks;
        }

        private boolean running() {
            return running;
        }

        private void running(boolean running) {
            this.running = running;
        }
    }
}
