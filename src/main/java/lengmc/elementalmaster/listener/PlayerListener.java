package lengmc.elementalmaster.listener;

import lengmc.elementalmaster.service.ArenaService;
import lengmc.elementalmaster.service.ElementDisplayService;
import lengmc.elementalmaster.service.ElementItemService;
import lengmc.elementalmaster.service.ElementService;
import lengmc.elementalmaster.service.TrialService;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class PlayerListener implements Listener {
    private final ElementService elementService;
    private final ElementItemService itemService;
    private final ArenaService arenaService;
    private final TrialService trialService;
    private final ElementDisplayService displayService;

    public PlayerListener(ElementService elementService, ElementItemService itemService, ArenaService arenaService, TrialService trialService, ElementDisplayService displayService) {
        this.elementService = elementService;
        this.itemService = itemService;
        this.arenaService = arenaService;
        this.trialService = trialService;
        this.displayService = displayService;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        elementService.data(event.getPlayer());
        displayService.update(event.getPlayer());
        int given = itemService.giveStarterKit(event.getPlayer());
        if (given > 0) {
            event.getPlayer().sendMessage(ChatColor.AQUA + "已补发元素法器，右键即可释放技能。使用 /element kit 可再次补领。");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        arenaService.handleQuit(event.getPlayer());
        trialService.handleQuit(event.getPlayer());
        elementService.unload(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        arenaService.handleRespawn(event);
        trialService.handleRespawn(event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getBlockX() == event.getTo().getBlockX() && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }
        arenaService.handleMove(event.getPlayer());
        trialService.handleMove(event.getPlayer());
    }
}
