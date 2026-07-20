package lengmc.elementalmaster.command;

import lengmc.elementalmaster.service.ArenaService;
import lengmc.elementalmaster.service.ElementService;
import lengmc.elementalmaster.service.EnergyOrbService;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

public final class ElementAdminCommand implements CommandExecutor, TabCompleter {
    private final ElementService elementService;
    private final EnergyOrbService energyOrbService;
    private final ArenaService arenaService;

    public ElementAdminCommand(ElementService elementService, EnergyOrbService energyOrbService, ArenaService arenaService) {
        this.elementService = elementService;
        this.energyOrbService = energyOrbService;
        this.arenaService = arenaService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("elementalmaster.admin")) {
            sender.sendMessage(ChatColor.RED + "你没有权限使用该命令。");
            return true;
        }
        if (args.length == 0) {
            help(sender, label);
            return true;
        }
        return switch (args[0].toLowerCase()) {
            case "setlevel" -> setLevel(sender, args);
            case "setenergy" -> setEnergy(sender, args);
            case "reset" -> reset(sender, args);
            case "spawnorb" -> spawnOrb(sender, args);
            case "reload" -> reload(sender);
            case "arena" -> arena(sender, args);
            default -> {
                help(sender, label);
                yield true;
            }
        };
    }

    private boolean setLevel(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "用法：/elementadmin setlevel <玩家> <等级>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "玩家不在线。");
            return true;
        }
        try {
            elementService.setLevel(target, Integer.parseInt(args[2]));
            sender.sendMessage(ChatColor.GREEN + "已设置 " + target.getName() + " 的元素等级。");
        } catch (NumberFormatException exception) {
            sender.sendMessage(ChatColor.RED + "等级必须是数字。");
        }
        return true;
    }

    private boolean setEnergy(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "用法：/elementadmin setenergy <玩家> <数值>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "玩家不在线。");
            return true;
        }
        try {
            elementService.setEnergy(target, Integer.parseInt(args[2]));
            sender.sendMessage(ChatColor.GREEN + "已设置 " + target.getName() + " 的元素值。");
        } catch (NumberFormatException exception) {
            sender.sendMessage(ChatColor.RED + "元素值必须是数字。");
        }
        return true;
    }

    private boolean reset(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "用法：/elementadmin reset <玩家>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "玩家不在线。");
            return true;
        }
        elementService.resetElement(target);
        sender.sendMessage(ChatColor.GREEN + "已重置 " + target.getName() + " 的元素数据。");
        return true;
    }

    private boolean reload(CommandSender sender) {
        elementService.reloadConfig();
        sender.sendMessage(ChatColor.GREEN + "ElementalMaster 配置已重载。");
        return true;
    }

    private boolean spawnOrb(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("只有玩家可以生成能量球。");
            return true;
        }
        int amount = 50;
        if (args.length >= 2) {
            try {
                amount = Math.max(1, Integer.parseInt(args[1]));
            } catch (NumberFormatException exception) {
                player.sendMessage(ChatColor.RED + "恢复量必须是数字。");
                return true;
            }
        }
        energyOrbService.spawn(player.getLocation(), amount);
        player.sendMessage(ChatColor.GREEN + "已在当前位置生成元素能量球，恢复量：" + amount);
        return true;
    }

    private boolean arena(CommandSender sender, String[] args) {
        if (args.length < 2 || args[1].equalsIgnoreCase("list")) {
            sender.sendMessage(ChatColor.GOLD + "===== 元素竞技场 =====");
            if (arenaService.arenaNames().isEmpty()) {
                sender.sendMessage(ChatColor.YELLOW + "暂无竞技场。站在原版地图中使用 /elementadmin arena create 默认 35 创建。");
                return true;
            }
            for (String name : arenaService.arenaNames()) {
                sender.sendMessage(arenaService.describeArena(name));
            }
            return true;
        }
        if (args[1].equalsIgnoreCase("create")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("只有玩家可以在当前位置创建竞技场。");
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(ChatColor.RED + "用法：/elementadmin arena create <名称> [半径]");
                return true;
            }
            int radius = 35;
            if (args.length >= 4) {
                try {
                    radius = Integer.parseInt(args[3]);
                } catch (NumberFormatException exception) {
                    sender.sendMessage(ChatColor.RED + "半径必须是数字。");
                    return true;
                }
            }
            arenaService.createArena(player, args[2], radius);
            return true;
        }
        if (args[1].equalsIgnoreCase("start")) {
            if (args.length < 3 || !arenaService.start(args[2])) {
                sender.sendMessage(ChatColor.RED + "无法开始竞技场，需要存在该竞技场并至少有2名玩家等待。");
            } else {
                sender.sendMessage(ChatColor.GREEN + "竞技场已开始。");
            }
            return true;
        }
        if (args[1].equalsIgnoreCase("delete")) {
            if (args.length < 3) {
                sender.sendMessage(ChatColor.RED + "用法：/elementadmin arena delete <名称>");
                return true;
            }
            if (arenaService.deleteArena(args[2])) {
                sender.sendMessage(ChatColor.GREEN + "竞技场已删除。");
            } else {
                sender.sendMessage(ChatColor.RED + "竞技场正在进行中，无法删除。");
            }
            return true;
        }
        sender.sendMessage(ChatColor.RED + "用法：/elementadmin arena list|create|start|delete");
        return true;
    }

    private void help(CommandSender sender, String label) {
        sender.sendMessage(ChatColor.GOLD + "===== ElementalMaster Admin =====");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " setlevel <玩家> <等级>");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " setenergy <玩家> <数值>");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " reset <玩家>");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " spawnorb [恢复量]");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " reload");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " arena list");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " arena create <名称> [半径]" + ChatColor.GRAY + " - 在原版地图当前位置圈出竞技场");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " arena start <名称>");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " arena delete <名称>");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("elementalmaster.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return List.of("setlevel", "setenergy", "reset", "spawnorb", "reload", "arena").stream()
                    .filter(value -> value.startsWith(args[0].toLowerCase()))
                    .toList();
        }
        return null;
    }
}
