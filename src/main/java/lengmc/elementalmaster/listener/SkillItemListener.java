package lengmc.elementalmaster.listener;

import lengmc.elementalmaster.service.ElementItemService;
import lengmc.elementalmaster.service.SkillService;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;

public final class SkillItemListener implements Listener {
    private final SkillService skillService;
    private final ElementItemService itemService;

    public SkillItemListener(SkillService skillService, ElementItemService itemService) {
        this.skillService = skillService;
        this.itemService = itemService;
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        int slot = itemService.skillSlot(event.getItem());
        if (slot <= 0) {
            return;
        }
        event.setCancelled(true);
        if (skillService.cast(event.getPlayer(), slot)) {
            return;
        }
        event.getPlayer().sendActionBar(ChatColor.YELLOW + "提示：/element info 查看元素值与冷却");
    }
}
