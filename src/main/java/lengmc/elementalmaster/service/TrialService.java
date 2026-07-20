package lengmc.elementalmaster.service;

import lengmc.elementalmaster.model.ElementType;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class TrialService {
    private final JavaPlugin plugin;
    private final ElementService elementService;
    private final ElementItemService itemService;
    private final Map<UUID, TrialSession> sessions = new HashMap<>();
    private final Map<UUID, UUID> monsterOwners = new HashMap<>();

    public TrialService(JavaPlugin plugin, ElementService elementService, ElementItemService itemService) {
        this.plugin = plugin;
        this.elementService = elementService;
        this.itemService = itemService;
    }

    public boolean start(Player player) {
        if (!elementService.data(player).hasElement()) {
            player.sendMessage(ChatColor.RED + "先使用 /element choose <火|水|土|风> 选择元素。");
            return false;
        }
        if (sessions.containsKey(player.getUniqueId())) {
            player.sendMessage(ChatColor.YELLOW + "你已经在修炼试炼中，使用 /element leave 退出。");
            return false;
        }
        TrialSession session = new TrialSession(player.getUniqueId(), player.getLocation().clone());
        sessions.put(player.getUniqueId(), session);
        itemService.giveStarterKit(player);
        elementService.restoreEnergyToMax(player);
        player.sendMessage(ChatColor.GOLD + "修炼试炼开始！" + ChatColor.GRAY + "在原版地图当前位置挑战" + maxWave() + "波元素之灵。离中心过远会被拉回。");
        spawnWave(player, session);
        return true;
    }

    public boolean leave(Player player, boolean message) {
        TrialSession session = sessions.remove(player.getUniqueId());
        if (session == null) {
            if (message) {
                player.sendMessage(ChatColor.YELLOW + "你当前没有加入修炼试炼。");
            }
            return false;
        }
        clearMonsters(session);
        elementService.recordTrial(player, session.wave(), session.score());
        if (message) {
            player.sendMessage(ChatColor.GREEN + "试炼结束，最高波数 " + session.wave() + "，获得试炼积分 " + session.score() + "。");
        }
        return true;
    }

    public void handleQuit(Player player) {
        leave(player, false);
    }

    public void handleRespawn(PlayerRespawnEvent event) {
        TrialSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session == null) {
            return;
        }
        event.setRespawnLocation(session.center());
        Bukkit.getScheduler().runTaskLater(plugin, () -> leave(event.getPlayer(), true), 1L);
    }

    public void handleMove(Player player) {
        TrialSession session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        if (!player.getWorld().equals(session.center().getWorld()) || player.getLocation().distanceSquared(session.center()) > trialRadius() * trialRadius()) {
            player.teleport(session.center());
            player.sendActionBar(ChatColor.RED + "修炼试炼范围为中心" + trialRadius() + "格");
        }
    }

    public boolean isInTrial(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    public boolean handleDeath(EntityDeathEvent event) {
        UUID owner = monsterOwners.remove(event.getEntity().getUniqueId());
        if (owner == null) {
            return false;
        }
        TrialSession session = sessions.get(owner);
        Player player = Bukkit.getPlayer(owner);
        if (session == null || player == null) {
            return true;
        }
        session.monsters().remove(event.getEntity().getUniqueId());
        int gain = (5 + session.wave()) * Math.max(1, plugin.getConfig().getInt("trial.reward-score-multiplier", 1));
        session.score(session.score() + gain);
        elementService.restoreEnergy(player, plugin.getConfig().getInt("element.kill-restore.monster", 10));
        player.spawnParticle(elementService.data(player).elementType().particle(), event.getEntity().getLocation().add(0, 1, 0), 25, 0.5, 0.6, 0.5, 0.05);
        if (session.monsters().isEmpty()) {
            if (session.wave() >= maxWave()) {
                finish(player, session);
            } else {
                Bukkit.getScheduler().runTaskLater(plugin, () -> spawnWave(player, session), 45L);
            }
        }
        return true;
    }

    public boolean ownsMonster(Entity entity) {
        return monsterOwners.containsKey(entity.getUniqueId());
    }

    private void spawnWave(Player player, TrialSession session) {
        if (!sessions.containsKey(player.getUniqueId())) {
            return;
        }
        session.wave(session.wave() + 1);
        int count = 2 + session.wave();
        boolean boss = session.wave() == 5 || session.wave() == 10;
        player.sendMessage(ChatColor.YELLOW + "第 " + session.wave() + " 波元素之灵来袭！" + (boss ? ChatColor.RED + " Boss出现！" : ""));
        player.playSound(player.getLocation(), Sound.EVENT_RAID_HORN, 0.8f, 1.2f);
        for (int i = 0; i < count; i++) {
            EntityType type = pickMonster(session.wave());
            LivingEntity monster = (LivingEntity) player.getWorld().spawnEntity(spawnAround(session.center()), type);
            ElementType element = ElementType.values()[ThreadLocalRandom.current().nextInt(ElementType.values().length)];
            monster.setCustomName(element.color() + element.displayName() + "元素之灵 Lv." + session.wave());
            monster.setCustomNameVisible(true);
            double health = 12.0 + session.wave() * 3.0;
            if (monster.getAttribute(Attribute.MAX_HEALTH) != null) {
                monster.getAttribute(Attribute.MAX_HEALTH).setBaseValue(health);
            }
            monster.setHealth(Math.min(health, monster.getAttribute(Attribute.MAX_HEALTH) == null ? health : monster.getAttribute(Attribute.MAX_HEALTH).getValue()));
            monster.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 60, Math.min(2, session.wave() / 4)));
            if (monster instanceof Zombie zombie) {
                zombie.setBaby(false);
            }
            session.monsters().add(monster.getUniqueId());
            monsterOwners.put(monster.getUniqueId(), player.getUniqueId());
            plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
                if (!monster.isValid() || monster.isDead() || !sessions.containsKey(player.getUniqueId())) {
                    task.cancel();
                    return;
                }
                monster.getWorld().spawnParticle(element.particle(), monster.getLocation().add(0, 1, 0), 4, 0.25, 0.35, 0.25, 0.01);
            }, 0L, 10L);
        }
        if (boss) {
            LivingEntity bossEntity = (LivingEntity) player.getWorld().spawnEntity(spawnAround(session.center()), EntityType.IRON_GOLEM);
            bossEntity.setCustomName(ChatColor.DARK_PURPLE + "元素守卫 Boss Lv." + session.wave());
            bossEntity.setCustomNameVisible(true);
            if (bossEntity.getAttribute(Attribute.MAX_HEALTH) != null) {
                bossEntity.getAttribute(Attribute.MAX_HEALTH).setBaseValue(80.0 + session.wave() * 10.0);
            }
            bossEntity.setHealth(bossEntity.getAttribute(Attribute.MAX_HEALTH) == null ? 100.0 : bossEntity.getAttribute(Attribute.MAX_HEALTH).getValue());
            session.monsters().add(bossEntity.getUniqueId());
            monsterOwners.put(bossEntity.getUniqueId(), player.getUniqueId());
        }
    }

    private void finish(Player player, TrialSession session) {
        player.sendMessage(ChatColor.GOLD + "恭喜通关修炼试炼！获得试炼积分 " + session.score() + " 和元素重置卷轴。");
        player.getInventory().addItem(itemService.createResetScroll());
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        elementService.recordTrial(player, session.wave(), session.score());
        sessions.remove(player.getUniqueId());
        clearMonsters(session);
    }

    private void clearMonsters(TrialSession session) {
        for (UUID uuid : new ArrayList<>(session.monsters())) {
            Entity entity = Bukkit.getEntity(uuid);
            if (entity != null) {
                entity.remove();
            }
            monsterOwners.remove(uuid);
        }
        session.monsters().clear();
    }

    private EntityType pickMonster(int wave) {
        List<EntityType> types = wave >= 6
                ? List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.HUSK, EntityType.STRAY)
                : List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER);
        return types.get(ThreadLocalRandom.current().nextInt(types.size()));
    }

    private Location spawnAround(Location center) {
        double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        double radius = ThreadLocalRandom.current().nextDouble(10.0, 22.0);
        int x = center.getBlockX() + (int) Math.round(Math.cos(angle) * radius);
        int z = center.getBlockZ() + (int) Math.round(Math.sin(angle) * radius);
        int y = center.getWorld().getHighestBlockYAt(x, z) + 1;
        return new Location(center.getWorld(), x + 0.5, y, z + 0.5);
    }

    private int maxWave() {
        return Math.max(1, plugin.getConfig().getInt("trial.max-wave", 10));
    }

    private int trialRadius() {
        return Math.max(20, plugin.getConfig().getInt("trial.radius", 45));
    }

    private static final class TrialSession {
        private final UUID player;
        private final Location center;
        private final Set<UUID> monsters = new HashSet<>();
        private int wave;
        private int score;

        private TrialSession(UUID player, Location center) {
            this.player = player;
            this.center = center;
        }

        private Location center() {
            return center;
        }

        private Set<UUID> monsters() {
            return monsters;
        }

        private int wave() {
            return wave;
        }

        private void wave(int wave) {
            this.wave = wave;
        }

        private int score() {
            return score;
        }

        private void score(int score) {
            this.score = score;
        }
    }
}
