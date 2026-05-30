package lengmc.elementalmaster;

import lengmc.elementalmaster.command.ElementAdminCommand;
import lengmc.elementalmaster.command.ElementCommand;
import lengmc.elementalmaster.listener.CombatListener;
import lengmc.elementalmaster.listener.EnergyOrbListener;
import lengmc.elementalmaster.listener.PlayerListener;
import lengmc.elementalmaster.service.ElementService;
import lengmc.elementalmaster.service.EnergyOrbService;
import lengmc.elementalmaster.service.SkillService;
import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class ElementalMasterPlugin extends JavaPlugin {
    private ElementService elementService;
    private SkillService skillService;
    private EnergyOrbService energyOrbService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        PluginDescriptionFile description = getDescription();
        getLogger().info("========================================");
        getLogger().info("ElementalMaster 元素大师 正在加载");
        getLogger().info("版本: " + description.getVersion());
        getLogger().info("开发者: lengmc");
        getLogger().info("核心版本: Paper 1.21.8");
        getLogger().info("========================================");

        elementService = new ElementService(this);
        skillService = new SkillService(this, elementService);
        energyOrbService = new EnergyOrbService(this);

        ElementCommand command = new ElementCommand(elementService, skillService);
        Objects.requireNonNull(getCommand("element")).setExecutor(command);
        Objects.requireNonNull(getCommand("element")).setTabCompleter(command);

        ElementAdminCommand adminCommand = new ElementAdminCommand(elementService, energyOrbService);
        Objects.requireNonNull(getCommand("elementadmin")).setExecutor(adminCommand);
        Objects.requireNonNull(getCommand("elementadmin")).setTabCompleter(adminCommand);

        getServer().getPluginManager().registerEvents(new PlayerListener(elementService), this);
        getServer().getPluginManager().registerEvents(new CombatListener(elementService), this);
        getServer().getPluginManager().registerEvents(new EnergyOrbListener(elementService, energyOrbService), this);

        elementService.loadOnlinePlayers();
        elementService.startEnergyRegeneration();
        getLogger().info("ElementalMaster 加载完成，当前在线玩家: " + Bukkit.getOnlinePlayers().size());
    }

    @Override
    public void onDisable() {
        getLogger().info("========================================");
        getLogger().info("ElementalMaster 元素大师 正在卸载");
        getLogger().info("正在保存玩家元素数据...");
        if (elementService != null) {
            elementService.saveAll();
        }
        getLogger().info("玩家元素数据保存完成");
        getLogger().info("版本: " + getDescription().getVersion());
        getLogger().info("开发者: lengmc");
        getLogger().info("ElementalMaster 已安全卸载");
        getLogger().info("========================================");
    }
}
