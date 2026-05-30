package lengmc.elementalmaster.listener;

import lengmc.elementalmaster.service.ElementService;
import lengmc.elementalmaster.service.EnergyOrbService;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;

public final class EnergyOrbListener implements Listener {
    private final ElementService elementService;
    private final EnergyOrbService energyOrbService;

    public EnergyOrbListener(ElementService elementService, EnergyOrbService energyOrbService) {
        this.elementService = elementService;
        this.energyOrbService = energyOrbService;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(PlayerAttemptPickupItemEvent event) {
        int amount = energyOrbService.amount(event.getItem().getItemStack());
        if (amount <= 0) {
            return;
        }
        event.setCancelled(true);
        event.getItem().remove();
        elementService.restoreEnergy(event.getPlayer(), amount);
        event.getPlayer().sendMessage(ChatColor.AQUA + "你吸收了元素能量球，恢复 " + amount + " 点元素值。");
        event.getPlayer().playSound(event.getPlayer().getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.4f);
    }
}
