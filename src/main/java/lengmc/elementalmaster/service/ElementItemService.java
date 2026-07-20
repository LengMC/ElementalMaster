package lengmc.elementalmaster.service;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;

public final class ElementItemService {
    private final JavaPlugin plugin;
    private final ElementService elementService;
    private final NamespacedKey skillItemKey;

    public ElementItemService(JavaPlugin plugin, ElementService elementService) {
        this.plugin = plugin;
        this.elementService = elementService;
        skillItemKey = new NamespacedKey(plugin, "element_skill_item");
    }

    public int giveStarterKit(Player player) {
        int given = 0;
        for (int slot = 1; slot <= 3; slot++) {
            if (hasSkillItem(player, slot)) {
                continue;
            }
            give(player, createSkillItem(slot));
            given++;
        }
        return given;
    }

    public ItemStack createSkillItem(int slot) {
        ItemStack item = new ItemStack(skillMaterial(slot));
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(skillName(slot));
        meta.setLore(skillLore(slot));
        meta.getPersistentDataContainer().set(skillItemKey, PersistentDataType.INTEGER, slot);
        item.setItemMeta(meta);
        return item;
    }

    public int skillSlot(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return 0;
        }
        return item.getItemMeta().getPersistentDataContainer().getOrDefault(skillItemKey, PersistentDataType.INTEGER, 0);
    }

    public ItemStack createResetScroll() {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + "元素重置卷轴");
        meta.setLore(List.of(ChatColor.GRAY + "手持后使用 /element reset 可重选元素"));
        meta.getPersistentDataContainer().set(elementService.resetScrollKey(), PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isResetScroll(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(elementService.resetScrollKey(), PersistentDataType.BYTE);
    }

    private void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    private boolean hasSkillItem(Player player, int slot) {
        PlayerInventory inventory = player.getInventory();
        for (ItemStack item : inventory.getContents()) {
            if (skillSlot(item) == slot) {
                return true;
            }
        }
        return skillSlot(inventory.getItemInOffHand()) == slot;
    }

    private Material skillMaterial(int slot) {
        return switch (slot) {
            case 1 -> Material.STICK;
            case 2 -> Material.PAPER;
            case 3 -> Material.FEATHER;
            default -> Material.STICK;
        };
    }

    private String skillName(int slot) {
        return switch (slot) {
            case 1 -> ChatColor.GOLD + "元素法杖·一式";
            case 2 -> ChatColor.AQUA + "元素法符·二式";
            case 3 -> ChatColor.LIGHT_PURPLE + "元素羽印·终式";
            default -> ChatColor.WHITE + "元素法器";
        };
    }

    private List<String> skillLore(int slot) {
        return List.of(
                ChatColor.GRAY + "右键释放当前元素的技能 " + slot,
                ChatColor.GRAY + "先使用 /element choose <火|水|土|风> 选择元素",
                ChatColor.DARK_GRAY + "原版材料法器，可用 /element kit 补领"
        );
    }
}
