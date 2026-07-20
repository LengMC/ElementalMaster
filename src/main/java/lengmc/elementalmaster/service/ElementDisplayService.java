package lengmc.elementalmaster.service;

import lengmc.elementalmaster.model.ElementRank;
import lengmc.elementalmaster.model.PlayerElementData;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

public final class ElementDisplayService {
    private final JavaPlugin plugin;
    private final ElementService elementService;

    public ElementDisplayService(JavaPlugin plugin, ElementService elementService) {
        this.plugin = plugin;
        this.elementService = elementService;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, 20L, 40L);
    }

    public void updateAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            update(player);
        }
    }

    public void update(Player player) {
        PlayerElementData data = elementService.data(player);
        String prefix = prefix(data);
        player.setDisplayName(prefix + player.getName() + ChatColor.RESET);
        player.setPlayerListName(prefix + player.getName());
        player.setPlayerListHeaderFooter(
                ChatColor.GOLD + "元素大师" + ChatColor.GRAY + " | " + ChatColor.WHITE + "LengMC",
                footer(data)
        );
        updateScoreboard(player, data);
    }

    public String chatName(Player player) {
        PlayerElementData data = elementService.data(player);
        return prefix(data) + player.getName() + ChatColor.RESET;
    }

    private String prefix(PlayerElementData data) {
        if (!data.hasElement()) {
            return ChatColor.DARK_GRAY + "[未觉醒] " + ChatColor.GRAY;
        }
        ElementRank rank = ElementRank.fromLevel(data.level());
        return data.elementType().color() + "[" + data.elementType().displayName() + "·" + rank.displayName() + "] " + ChatColor.WHITE;
    }

    private String footer(PlayerElementData data) {
        if (!data.hasElement()) {
            return ChatColor.GRAY + "使用 /element choose <火|水|土|风> 选择元素，/element kit 领取法器";
        }
        return ChatColor.GRAY + "等级 " + ChatColor.WHITE + data.level()
                + ChatColor.GRAY + " | 元素值 " + ChatColor.WHITE + data.energy() + "/" + elementService.maxEnergy(data)
                + ChatColor.GRAY + " | 积分 " + ChatColor.WHITE + data.score();
    }

    private void updateScoreboard(Player player, PlayerElementData data) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = scoreboard.registerNewObjective("em", "dummy", ChatColor.GOLD + "元素积分榜");
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        add(objective, ChatColor.GRAY + "玩家: " + ChatColor.WHITE + player.getName(), 12);
        if (data.hasElement()) {
            add(objective, ChatColor.GRAY + "元素: " + data.elementType().coloredName(), 11);
            add(objective, ChatColor.GRAY + "等阶: " + ChatColor.WHITE + ElementRank.fromLevel(data.level()).displayName(), 10);
            add(objective, ChatColor.GRAY + "等级: " + ChatColor.WHITE + data.level(), 9);
            add(objective, ChatColor.GRAY + "元素值: " + ChatColor.WHITE + data.energy() + "/" + elementService.maxEnergy(data), 8);
        } else {
            add(objective, ChatColor.YELLOW + "使用 /element choose", 11);
            add(objective, ChatColor.YELLOW + "选择你的元素", 10);
        }
        add(objective, unique(ChatColor.AQUA + " ", 7), 7);
        add(objective, ChatColor.GRAY + "胜场: " + ChatColor.WHITE + data.wins(), 6);
        add(objective, ChatColor.GRAY + "击杀: " + ChatColor.WHITE + data.kills(), 5);
        add(objective, ChatColor.GRAY + "试炼: " + ChatColor.WHITE + data.bestTrialWave() + "波", 4);
        add(objective, ChatColor.GRAY + "积分: " + ChatColor.WHITE + data.score(), 3);
        add(objective, unique(ChatColor.GOLD + " ", 2), 2);
        add(objective, ChatColor.YELLOW + "榜首见 /element top", 1);
        player.setScoreboard(scoreboard);
    }

    private String unique(String text, int score) {
        return text + ChatColor.values()[score % ChatColor.values().length];
    }

    private void add(Objective objective, String text, int score) {
        String entry = text.length() > 40 ? text.substring(0, 40) : text;
        objective.getScore(entry).setScore(score);
    }
}
