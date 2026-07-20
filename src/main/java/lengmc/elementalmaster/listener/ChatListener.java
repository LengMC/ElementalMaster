package lengmc.elementalmaster.listener;

import lengmc.elementalmaster.service.ElementDisplayService;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public final class ChatListener implements Listener {
    private final ElementDisplayService displayService;
    private final LegacyComponentSerializer serializer = LegacyComponentSerializer.legacySection();

    public ChatListener(ElementDisplayService displayService) {
        this.displayService = displayService;
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Component name = serializer.deserialize(displayService.chatName(event.getPlayer()));
        event.renderer((source, sourceDisplayName, message, viewer) -> name.append(Component.text(": ")).append(message));
    }
}
