package lengmc.elementalmaster;

import lengmc.elementalmaster.command.ElementAdminCommand;
import lengmc.elementalmaster.command.ElementCommand;
import lengmc.elementalmaster.listener.ChatListener;
import lengmc.elementalmaster.listener.CombatListener;
import lengmc.elementalmaster.listener.EnergyOrbListener;
import lengmc.elementalmaster.listener.PlayerListener;
import lengmc.elementalmaster.listener.SkillItemListener;
import lengmc.elementalmaster.service.ArenaService;
import lengmc.elementalmaster.service.ElementDisplayService;
import lengmc.elementalmaster.service.ElementItemService;
import lengmc.elementalmaster.service.ElementService;
import lengmc.elementalmaster.service.EnergyOrbService;
import lengmc.elementalmaster.service.SkillService;
import lengmc.elementalmaster.service.TrialService;
import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class ElementalMasterPlugin extends JavaPlugin {
    private ElementService elementService;
    private SkillService skillService;
    private EnergyOrbService energyOrbService;
    private ElementItemService itemService;
    private ArenaService arenaService;
    private TrialService trialService;
    private ElementDisplayService displayService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        PluginDescriptionFile description = getDescription();
        getLogger().info("========================================");
        getLogger().info("ElementalMaster 元素大师 正在加载");
        getLogger().info("版本: " + description.getVersion());
        getLogger().info("开发者: LengMC");
        getLogger().info("核心版本: Paper 1.21.8");
        getLogger().info("========================================");

        elementService = new ElementService(this);
        skillService = new SkillService(this, elementService);
        energyOrbService = new EnergyOrbService(this);
        itemService = new ElementItemService(this, elementService);
        arenaService = new ArenaService(this, elementService, energyOrbService);
        trialService = new TrialService(this, elementService, itemService);
        displayService = new ElementDisplayService(this, elementService);

        ElementCommand command = new ElementCommand(elementService, skillService, itemService, arenaService, trialService);
        Objects.requireNonNull(getCommand("element")).setExecutor(command);
        Objects.requireNonNull(getCommand("element")).setTabCompleter(command);

        ElementAdminCommand adminCommand = new ElementAdminCommand(elementService, energyOrbService, arenaService);
        Objects.requireNonNull(getCommand("elementadmin")).setExecutor(adminCommand);
        Objects.requireNonNull(getCommand("elementadmin")).setTabCompleter(adminCommand);

        getServer().getPluginManager().registerEvents(new PlayerListener(elementService, itemService, arenaService, trialService, displayService), this);
        getServer().getPluginManager().registerEvents(new CombatListener(elementService, arenaService, trialService), this);
        getServer().getPluginManager().registerEvents(new EnergyOrbListener(elementService, energyOrbService), this);
        getServer().getPluginManager().registerEvents(new SkillItemListener(skillService, itemService), this);
        getServer().getPluginManager().registerEvents(new ChatListener(displayService), this);

        elementService.loadOnlinePlayers();
        elementService.startEnergyRegeneration();
        displayService.start();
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
        getLogger().info("ElementalMaster 已安全卸载");
        getLogger().info("========================================");
    }
}
