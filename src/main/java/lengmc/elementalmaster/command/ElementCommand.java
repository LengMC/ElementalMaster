package lengmc.elementalmaster.command;

import lengmc.elementalmaster.model.ElementRank;
import lengmc.elementalmaster.model.ElementType;
import lengmc.elementalmaster.model.PlayerElementData;
import lengmc.elementalmaster.service.ElementService;
import lengmc.elementalmaster.service.SkillService;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class ElementCommand implements CommandExecutor, TabCompleter {
    private final ElementService elementService;
    private final SkillService skillService;

    public ElementCommand(ElementService elementService, SkillService skillService) {
        this.elementService = elementService;
        this.skillService = skillService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender, label);
            return true;
        }
        return switch (args[0].toLowerCase()) {
            case "choose", "select" -> choose(sender, args);
            case "info" -> info(sender);
            case "stats" -> stats(sender);
            case "skills" -> skills(sender);
            case "cast", "skill" -> cast(sender, args);
            case "top" -> top(sender);
            case "join" -> placeholder(sender, "游戏模式匹配功能会在竞技场系统完成后开放。");
            case "leave" -> placeholder(sender, "你当前没有加入任何元素玩法房间。");
            case "reset" -> reset(sender);
            case "scroll" -> scroll(sender, args);
            default -> {
                sendHelp(sender, label);
                yield true;
            }
        };
    }

    private boolean choose(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("只有玩家可以选择元素。");
            return true;
        }
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "用法：/element choose <火|水|土|风>");
            return true;
        }
        PlayerElementData data = elementService.data(player);
        if (data.hasElement()) {
            player.sendMessage(ChatColor.RED + "你已经选择过元素，需使用元素重置卷轴后才能重选。");
            return true;
        }
        ElementType type = ElementType.fromInput(args[1]);
        if (type == null) {
            player.sendMessage(ChatColor.RED + "未知元素，可选：火、水、土、风。");
            return true;
        }
        elementService.chooseElement(player, type);
        return true;
    }

    private boolean info(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("只有玩家可以查看自身元素信息。");
            return true;
        }
        PlayerElementData data = elementService.data(player);
        if (!data.hasElement()) {
            player.sendMessage(ChatColor.YELLOW + "你还没有选择元素，使用 /element choose <火|水|土|风>。");
            return true;
        }
        int maxEnergy = elementService.maxEnergy(data);
        player.sendMessage(ChatColor.GOLD + "===== 元素大师 =====");
        player.sendMessage(ChatColor.GRAY + "元素：" + data.elementType().coloredName());
        player.sendMessage(ChatColor.GRAY + "等阶：" + ChatColor.WHITE + ElementRank.fromLevel(data.level()).displayName());
        player.sendMessage(ChatColor.GRAY + "等级：" + ChatColor.WHITE + data.level());
        player.sendMessage(ChatColor.GRAY + "熟练度：" + ChatColor.WHITE + data.mastery() + "/" + elementService.requiredMastery(data.level()));
        player.sendMessage(ChatColor.GRAY + "元素值：" + ChatColor.WHITE + data.energy() + "/" + maxEnergy);
        for (int slot = 1; slot <= 3; slot++) {
            SkillService.SkillInfo skill = skillService.skillInfo(data.elementType(), slot);
            player.sendMessage(ChatColor.GRAY + "技能" + slot + "：" + ChatColor.WHITE + skill.name() + ChatColor.GRAY + " 消耗" + skill.cost() + " 冷却" + skill.cooldownSeconds() + "秒");
        }
        return true;
    }

    private boolean cast(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("只有玩家可以释放技能。");
            return true;
        }
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "用法：/element cast <1|2|3>");
            return true;
        }
        try {
            skillService.cast(player, Integer.parseInt(args[1]));
        } catch (NumberFormatException exception) {
            player.sendMessage(ChatColor.RED + "技能编号必须是 1、2、3。");
        }
        return true;
    }

    private boolean skills(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("只有玩家可以查看技能。");
            return true;
        }
        PlayerElementData data = elementService.data(player);
        if (!data.hasElement()) {
            player.sendMessage(ChatColor.YELLOW + "你还没有选择元素，使用 /element choose <火|水|土|风>。");
            return true;
        }
        player.sendMessage(ChatColor.GOLD + "===== 元素技能 =====");
        for (int slot = 1; slot <= 3; slot++) {
            SkillService.SkillInfo skill = skillService.skillInfo(data.elementType(), slot);
            player.sendMessage(ChatColor.YELLOW + "/element cast " + slot + ChatColor.GRAY + " - " + ChatColor.WHITE + skill.name() + ChatColor.GRAY + "，消耗 " + skill.cost() + "，冷却 " + skill.cooldownSeconds() + " 秒");
        }
        return true;
    }

    private boolean stats(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("只有玩家可以查看统计。");
            return true;
        }
        PlayerElementData data = elementService.data(player);
        player.sendMessage(ChatColor.GOLD + "===== 元素统计 =====");
        player.sendMessage(ChatColor.GRAY + "玩家击杀：" + ChatColor.WHITE + data.kills());
        player.sendMessage(ChatColor.GRAY + "怪物击杀：" + ChatColor.WHITE + data.monsterKills());
        player.sendMessage(ChatColor.GRAY + "死亡次数：" + ChatColor.WHITE + data.deaths());
        player.sendMessage(ChatColor.GRAY + "胜场：" + ChatColor.WHITE + data.wins());
        player.sendMessage(ChatColor.GRAY + "综合积分：" + ChatColor.WHITE + data.score());
        return true;
    }

    private boolean top(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "===== 元素排行榜 =====");
        List<PlayerElementData> topPlayers = elementService.topPlayers(10);
        if (topPlayers.isEmpty()) {
            sender.sendMessage(ChatColor.YELLOW + "暂无排行榜数据。");
            return true;
        }
        for (int index = 0; index < topPlayers.size(); index++) {
            PlayerElementData data = topPlayers.get(index);
            String element = data.hasElement() ? data.elementType().displayName() : "未选择";
            sender.sendMessage(ChatColor.YELLOW + String.valueOf(index + 1) + ". " + ChatColor.WHITE + elementService.playerName(data.uuid()) + ChatColor.GRAY + " 元素:" + element + " 等级:" + data.level() + " 积分:" + data.score());
        }
        return true;
    }

    private boolean placeholder(CommandSender sender, String message) {
        sender.sendMessage(ChatColor.YELLOW + message);
        return true;
    }

    private boolean reset(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("只有玩家可以重置元素。");
            return true;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!isResetScroll(item)) {
            player.sendMessage(ChatColor.RED + "请手持元素重置卷轴再使用该命令。");
            return true;
        }
        item.setAmount(item.getAmount() - 1);
        elementService.resetElement(player);
        return true;
    }

    private boolean scroll(CommandSender sender, String[] args) {
        if (!sender.hasPermission("elementalmaster.admin")) {
            sender.sendMessage(ChatColor.RED + "你没有权限使用该命令。");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "用法：/element scroll <玩家>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "玩家不在线。");
            return true;
        }
        target.getInventory().addItem(createResetScroll());
        sender.sendMessage(ChatColor.GREEN + "已给予 " + target.getName() + " 元素重置卷轴。");
        return true;
    }

    private ItemStack createResetScroll() {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + "元素重置卷轴");
        meta.setLore(List.of(ChatColor.GRAY + "手持后使用 /element reset 可重选元素"));
        meta.getPersistentDataContainer().set(elementService.resetScrollKey(), PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isResetScroll(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(elementService.resetScrollKey(), PersistentDataType.BYTE);
    }

    private void sendHelp(CommandSender sender, String label) {
        sender.sendMessage(ChatColor.GOLD + "===== ElementalMaster =====");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " choose <火|水|土|风>" + ChatColor.GRAY + " - 选择元素");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " info" + ChatColor.GRAY + " - 查看元素信息");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " skills" + ChatColor.GRAY + " - 查看技能列表");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " cast <1|2|3>" + ChatColor.GRAY + " - 释放技能");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " stats" + ChatColor.GRAY + " - 查看战斗统计");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " top" + ChatColor.GRAY + " - 查看排行榜");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " join <模式>" + ChatColor.GRAY + " - 加入游戏模式");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " leave" + ChatColor.GRAY + " - 离开当前游戏");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " reset" + ChatColor.GRAY + " - 消耗卷轴重置元素");
        if (sender.hasPermission("elementalmaster.admin")) {
            sender.sendMessage(ChatColor.YELLOW + "/" + label + " scroll <玩家>" + ChatColor.GRAY + " - 给予重置卷轴");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            List<String> values = new ArrayList<>(List.of("choose", "info", "skills", "stats", "top", "join", "leave", "cast", "reset"));
            if (sender.hasPermission("elementalmaster.admin")) {
                values.add("scroll");
            }
            return filter(values, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("choose")) {
            return filter(List.of("火", "水", "土", "风"), args[1]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("cast") || args[0].equalsIgnoreCase("skill"))) {
            return filter(List.of("1", "2", "3"), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("scroll")) {
            return null;
        }
        return List.of();
    }

    private List<String> filter(List<String> values, String prefix) {
        String lower = prefix.toLowerCase();
        return values.stream().filter(value -> value.toLowerCase().startsWith(lower)).toList();
    }
}
