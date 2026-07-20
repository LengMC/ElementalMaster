package lengmc.elementalmaster.service;

import lengmc.elementalmaster.model.ElementRank;
import lengmc.elementalmaster.model.ElementType;
import lengmc.elementalmaster.model.PlayerElementData;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ElementService {
    private final JavaPlugin plugin;
    private final Map<UUID, PlayerElementData> data = new HashMap<>();
    private final File dataFolder;
    private final NamespacedKey resetScrollKey;

    public ElementService(JavaPlugin plugin) {
        this.plugin = plugin;
        dataFolder = new File(plugin.getDataFolder(), "players");
        resetScrollKey = new NamespacedKey(plugin, "element_reset_scroll");
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            plugin.getLogger().warning("无法创建玩家数据目录");
        }
    }

    public NamespacedKey resetScrollKey() {
        return resetScrollKey;
    }

    public void reloadConfig() {
        plugin.reloadConfig();
    }

    public PlayerElementData data(Player player) {
        return data.computeIfAbsent(player.getUniqueId(), uuid -> load(player));
    }

    public void loadOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            data(player);
        }
    }

    public void unload(Player player) {
        save(player);
        data.remove(player.getUniqueId());
    }

    public void saveAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            save(player);
        }
        Collection<PlayerElementData> cached = data.values();
        for (PlayerElementData elementData : cached) {
            save(elementData);
        }
    }

    public void chooseElement(Player player, ElementType type) {
        PlayerElementData playerData = data(player);
        playerData.elementType(type);
        playerData.level(1);
        playerData.mastery(0);
        playerData.energy(maxEnergy(playerData));
        player.sendMessage(ChatColor.GREEN + "你已选择元素：" + type.coloredName());
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        save(player);
    }

    public void resetElement(Player player) {
        PlayerElementData playerData = data(player);
        playerData.elementType(null);
        playerData.energy(0);
        playerData.level(1);
        playerData.mastery(0);
        player.sendMessage(ChatColor.YELLOW + "你的元素已重置，请使用 /element choose <火|水|土|风> 重新选择。");
        save(player);
    }

    public void setLevel(Player player, int level) {
        PlayerElementData playerData = data(player);
        playerData.level(Math.max(1, Math.min(plugin.getConfig().getInt("element.max-level", 10), level)));
        playerData.energy(Math.min(playerData.energy(), maxEnergy(playerData)));
        save(player);
    }

    public void setEnergy(Player player, int energy) {
        PlayerElementData playerData = data(player);
        playerData.energy(Math.max(0, Math.min(maxEnergy(playerData), energy)));
        save(player);
    }

    public void recordKill(Player killer, boolean playerKill) {
        PlayerElementData playerData = data(killer);
        if (playerKill) {
            playerData.kills(playerData.kills() + 1);
        } else {
            playerData.monsterKills(playerData.monsterKills() + 1);
        }
        save(killer);
    }

    public void recordDeath(Player player) {
        PlayerElementData playerData = data(player);
        playerData.deaths(playerData.deaths() + 1);
        save(player);
    }

    public List<PlayerElementData> topPlayers(int limit) {
        loadStoredPlayers();
        return data.values().stream()
                .sorted(Comparator.comparingInt(PlayerElementData::score).reversed())
                .limit(limit)
                .toList();
    }

    public String playerName(UUID uuid) {
        return Bukkit.getOfflinePlayer(uuid).getName() == null ? uuid.toString().substring(0, 8) : Bukkit.getOfflinePlayer(uuid).getName();
    }

    public boolean consumeEnergy(Player player, int amount) {
        PlayerElementData playerData = data(player);
        if (playerData.energy() < amount) {
            player.sendMessage(ChatColor.RED + "元素值不足，需要 " + amount + " 点。当前：" + playerData.energy());
            return false;
        }
        playerData.energy(playerData.energy() - amount);
        return true;
    }

    public void restoreEnergy(Player player, int amount) {
        PlayerElementData playerData = data(player);
        if (!playerData.hasElement()) {
            return;
        }
        playerData.energy(Math.min(maxEnergy(playerData), playerData.energy() + amount));
    }

    public void restoreEnergyToMax(Player player) {
        PlayerElementData playerData = data(player);
        if (!playerData.hasElement()) {
            return;
        }
        playerData.energy(maxEnergy(playerData));
    }

    public void addWin(Player player) {
        PlayerElementData playerData = data(player);
        playerData.wins(playerData.wins() + 1);
        save(player);
    }

    public void recordTrial(Player player, int wave, int score) {
        PlayerElementData playerData = data(player);
        playerData.bestTrialWave(Math.max(playerData.bestTrialWave(), wave));
        playerData.trialScore(playerData.trialScore() + score);
        save(player);
    }

    public boolean hasRage(Player player) {
        PlayerElementData playerData = data(player);
        return playerData.rageExpireAt() > System.currentTimeMillis();
    }

    public void grantRage(Player player, int seconds) {
        PlayerElementData playerData = data(player);
        playerData.rageExpireAt(System.currentTimeMillis() + seconds * 1000L);
        player.sendMessage(ChatColor.RED + "元素狂暴！" + ChatColor.GRAY + "伤害提升20%，持续 " + seconds + " 秒。");
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.8f);
    }

    public int maxEnergy(PlayerElementData playerData) {
        ElementRank rank = ElementRank.fromLevel(playerData.level());
        return plugin.getConfig().getInt("element.rank-max-energy." + rank.configKey(), 100);
    }

    public void addMastery(Player player) {
        PlayerElementData playerData = data(player);
        if (!playerData.hasElement()) {
            return;
        }
        int maxLevel = plugin.getConfig().getInt("element.max-level", 10);
        if (playerData.level() >= maxLevel) {
            return;
        }
        int gain = plugin.getConfig().getInt("element.mastery-per-hit", 1);
        playerData.mastery(playerData.mastery() + gain);
        int required = requiredMastery(playerData.level());
        if (playerData.mastery() >= required) {
            playerData.mastery(playerData.mastery() - required);
            playerData.level(playerData.level() + 1);
            playerData.energy(maxEnergy(playerData));
            player.sendMessage(ChatColor.GOLD + "元素等级提升至 " + playerData.level() + " 级！当前等阶：" + ElementRank.fromLevel(playerData.level()).displayName());
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.5f);
        }
    }

    public int requiredMastery(int level) {
        int base = plugin.getConfig().getInt("element.level-up-base", 25);
        int growth = plugin.getConfig().getInt("element.level-up-growth", 15);
        return base + (level - 1) * growth;
    }

    public double damageMultiplier(Player attacker, Player victim) {
        PlayerElementData attackerData = data(attacker);
        PlayerElementData victimData = data(victim);
        if (!attackerData.hasElement()) {
            return 1.0;
        }
        double multiplier = 1.0 + (attackerData.level() - 1) * plugin.getConfig().getDouble("element.damage-per-level", 0.05);
        if (hasRage(attacker)) {
            multiplier *= plugin.getConfig().getDouble("element.rage.damage-multiplier", 1.2);
        }
        if (!victimData.hasElement()) {
            return multiplier;
        }
        ElementType attackerElement = attackerData.elementType();
        ElementType victimElement = victimData.elementType();
        if (attackerElement.counters(victimElement)) {
            multiplier *= plugin.getConfig().getDouble("element.advantage-multiplier", 1.2);
        } else if (victimElement.counters(attackerElement)) {
            multiplier *= plugin.getConfig().getDouble("element.disadvantage-multiplier", 0.8);
        }
        return multiplier;
    }

    public void startEnergyRegeneration() {
        int interval = Math.max(1, plugin.getConfig().getInt("element.auto-regen.interval-seconds", 5)) * 20;
        int amount = plugin.getConfig().getInt("element.auto-regen.amount", 2);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                restoreEnergy(player, amount);
            }
        }, interval, interval);
    }

    private PlayerElementData load(Player player) {
        File file = playerFile(player.getUniqueId());
        PlayerElementData playerData = new PlayerElementData(player.getUniqueId());
        if (!file.exists()) {
            return playerData;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String element = yaml.getString("element");
        if (element != null) {
            playerData.elementType(ElementType.valueOf(element));
        }
        playerData.energy(yaml.getInt("energy", 0));
        playerData.level(yaml.getInt("level", 1));
        playerData.mastery(yaml.getInt("mastery", 0));
        playerData.kills(yaml.getInt("stats.kills", 0));
        playerData.deaths(yaml.getInt("stats.deaths", 0));
        playerData.monsterKills(yaml.getInt("stats.monster-kills", 0));
        playerData.wins(yaml.getInt("stats.wins", 0));
        playerData.bestTrialWave(yaml.getInt("stats.best-trial-wave", 0));
        playerData.trialScore(yaml.getInt("stats.trial-score", 0));
        return playerData;
    }

    public void save(Player player) {
        save(data(player));
    }

    private void save(PlayerElementData playerData) {
        File file = playerFile(playerData.uuid());
        YamlConfiguration yaml = new YamlConfiguration();
        if (playerData.elementType() != null) {
            yaml.set("element", playerData.elementType().name());
        }
        yaml.set("energy", playerData.energy());
        yaml.set("level", playerData.level());
        yaml.set("mastery", playerData.mastery());
        yaml.set("stats.kills", playerData.kills());
        yaml.set("stats.deaths", playerData.deaths());
        yaml.set("stats.monster-kills", playerData.monsterKills());
        yaml.set("stats.wins", playerData.wins());
        yaml.set("stats.best-trial-wave", playerData.bestTrialWave());
        yaml.set("stats.trial-score", playerData.trialScore());
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("保存玩家元素数据失败：" + playerData.uuid());
        }
    }

    private void loadStoredPlayers() {
        File[] files = dataFolder.listFiles((directory, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            String name = file.getName().replace(".yml", "");
            try {
                UUID uuid = UUID.fromString(name);
                data.computeIfAbsent(uuid, ignored -> load(file, uuid));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private PlayerElementData load(File file, UUID uuid) {
        PlayerElementData playerData = new PlayerElementData(uuid);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String element = yaml.getString("element");
        if (element != null) {
            playerData.elementType(ElementType.valueOf(element));
        }
        playerData.energy(yaml.getInt("energy", 0));
        playerData.level(yaml.getInt("level", 1));
        playerData.mastery(yaml.getInt("mastery", 0));
        playerData.kills(yaml.getInt("stats.kills", 0));
        playerData.deaths(yaml.getInt("stats.deaths", 0));
        playerData.monsterKills(yaml.getInt("stats.monster-kills", 0));
        playerData.wins(yaml.getInt("stats.wins", 0));
        playerData.bestTrialWave(yaml.getInt("stats.best-trial-wave", 0));
        playerData.trialScore(yaml.getInt("stats.trial-score", 0));
        return playerData;
    }

    private File playerFile(UUID uuid) {
        return new File(dataFolder, uuid + ".yml");
    }
}
