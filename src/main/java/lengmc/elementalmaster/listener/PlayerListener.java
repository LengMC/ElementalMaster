package lengmc.elementalmaster.listener;

import lengmc.elementalmaster.service.ElementService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerListener implements Listener {
    private final ElementService elementService;

    public PlayerListener(ElementService elementService) {
        this.elementService = elementService;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        elementService.data(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        elementService.unload(event.getPlayer());
    }
}
