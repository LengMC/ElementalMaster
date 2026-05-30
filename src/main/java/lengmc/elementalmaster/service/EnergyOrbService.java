package lengmc.elementalmaster.service;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class EnergyOrbService {
    private final JavaPlugin plugin;
    private final NamespacedKey orbKey;

    public EnergyOrbService(JavaPlugin plugin) {
        this.plugin = plugin;
        orbKey = new NamespacedKey(plugin, "energy_orb");
    }

    public NamespacedKey orbKey() {
        return orbKey;
    }

    public Item spawn(Location location, int amount) {
        World world = location.getWorld();
        ItemStack itemStack = new ItemStack(Material.HEART_OF_THE_SEA);
        ItemMeta meta = itemStack.getItemMeta();
        meta.setDisplayName(ChatColor.AQUA + "元素能量球");
        meta.setLore(List.of(ChatColor.GRAY + "拾取恢复 " + amount + " 点元素值"));
        meta.getPersistentDataContainer().set(orbKey, PersistentDataType.INTEGER, amount);
        itemStack.setItemMeta(meta);
        Item item = world.dropItemNaturally(location, itemStack);
        item.setGlowing(true);
        item.setCustomName(ChatColor.AQUA + "元素能量球");
        item.setCustomNameVisible(true);
        return item;
    }

    public int amount(ItemStack itemStack) {
        if (itemStack == null || !itemStack.hasItemMeta()) {
            return 0;
        }
        return itemStack.getItemMeta().getPersistentDataContainer().getOrDefault(orbKey, PersistentDataType.INTEGER, 0);
    }
}
