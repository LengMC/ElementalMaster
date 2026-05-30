package lengmc.elementalmaster.service;

import lengmc.elementalmaster.model.ElementType;
import lengmc.elementalmaster.model.PlayerElementData;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SkillService {
    private final JavaPlugin plugin;
    private final ElementService elementService;
    private final Map<UUID, Map<Integer, Long>> cooldowns = new HashMap<>();

    public SkillService(JavaPlugin plugin, ElementService elementService) {
        this.plugin = plugin;
        this.elementService = elementService;
    }

    public boolean cast(Player player, int slot) {
        PlayerElementData data = elementService.data(player);
        if (!data.hasElement()) {
            player.sendMessage(ChatColor.RED + "你还没有选择元素，使用 /element choose <火|水|土|风>。");
            return false;
        }
        if (slot < 1 || slot > 3) {
            player.sendMessage(ChatColor.RED + "技能编号必须是 1、2、3。");
            return false;
        }
        SkillInfo info = skillInfo(data.elementType(), slot);
        if (isCooling(player, slot, info.cooldownSeconds())) {
            return false;
        }
        if (!elementService.consumeEnergy(player, info.cost())) {
            return false;
        }
        markCooldown(player, slot);
        execute(player, data.elementType(), slot);
        player.sendMessage(ChatColor.GRAY + "释放技能：" + data.elementType().color() + info.name());
        return true;
    }

    public SkillInfo skillInfo(ElementType type, int slot) {
        return switch (type) {
            case FIRE -> switch (slot) {
                case 1 -> new SkillInfo("烈焰冲击", 30, 3);
                case 2 -> new SkillInfo("火焰路径", 20, 8);
                default -> new SkillInfo("陨石天降", 80, 30);
            };
            case WATER -> switch (slot) {
                case 1 -> new SkillInfo("水流弹", 25, 3);
                case 2 -> new SkillInfo("治愈之雨", 35, 12);
                default -> new SkillInfo("海啸狂潮", 80, 30);
            };
            case EARTH -> switch (slot) {
                case 1 -> new SkillInfo("岩石投掷", 25, 3);
                case 2 -> new SkillInfo("大地护盾", 40, 15);
                default -> new SkillInfo("地震波", 80, 30);
            };
            case WIND -> switch (slot) {
                case 1 -> new SkillInfo("风刃", 20, 2);
                case 2 -> new SkillInfo("疾风步", 25, 10);
                default -> new SkillInfo("龙卷风", 80, 30);
            };
        };
    }

    private void execute(Player player, ElementType type, int slot) {
        switch (type) {
            case FIRE -> castFire(player, slot);
            case WATER -> castWater(player, slot);
            case EARTH -> castEarth(player, slot);
            case WIND -> castWind(player, slot);
        }
    }

    private void castFire(Player player, int slot) {
        if (slot == 1) {
            LivingEntity target = rayTarget(player, 24);
            trail(player, Particle.FLAME, 24);
            if (target != null) {
                damage(player, target, 7.0);
                target.setFireTicks(Math.max(target.getFireTicks(), 60));
            }
            player.playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.0f, 1.0f);
            return;
        }
        if (slot == 2) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 1));
            for (int i = 0; i < 10; i++) {
                int tick = i * 10;
                Bukkit.getScheduler().runTaskLater(plugin, () -> igniteNearby(player), tick);
            }
            player.playSound(player.getLocation(), Sound.BLOCK_FIRE_AMBIENT, 1.0f, 1.0f);
            return;
        }
        Location center = targetLocation(player, 24);
        player.getWorld().spawnParticle(Particle.LAVA, center.clone().add(0, 6, 0), 35, 2.5, 1.0, 2.5, 0.0);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            player.getWorld().spawnParticle(Particle.EXPLOSION, center, 4, 1.5, 0.4, 1.5, 0.0);
            player.getWorld().playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.4f, 0.8f);
            areaDamage(player, center, 5.0, 13.0, entity -> entity.setFireTicks(Math.max(entity.getFireTicks(), 100)));
        }, 25L);
    }

    private void castWater(Player player, int slot) {
        if (slot == 1) {
            LivingEntity target = rayTarget(player, 22);
            trail(player, Particle.SPLASH, 22);
            if (target != null) {
                damage(player, target, 5.0);
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
            }
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_SPLASH, 1.0f, 1.2f);
            return;
        }
        if (slot == 2) {
            for (int i = 0; i < 5; i++) {
                int tick = i * 20;
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    player.getWorld().spawnParticle(Particle.RAIN, player.getLocation().add(0, 2, 0), 50, 3, 1, 3, 0.1);
                    player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + 2.0));
                }, tick);
            }
            player.playSound(player.getLocation(), Sound.WEATHER_RAIN, 1.0f, 1.2f);
            return;
        }
        cone(player, 8.0, 70.0, target -> {
            damage(player, target, 9.0);
            target.setVelocity(target.getLocation().toVector().subtract(player.getLocation().toVector()).normalize().multiply(1.4).setY(0.4));
            target.getWorld().spawnParticle(Particle.SPLASH, target.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.2);
        });
        player.playSound(player.getLocation(), Sound.ENTITY_DOLPHIN_SPLASH, 1.0f, 0.7f);
    }

    private void castEarth(Player player, int slot) {
        if (slot == 1) {
            LivingEntity target = rayTarget(player, 18);
            trailBlock(player, 18);
            if (target != null) {
                damage(player, target, 6.0);
                target.setVelocity(player.getLocation().getDirection().normalize().multiply(0.8).setY(0.25));
            }
            player.playSound(player.getLocation(), Sound.BLOCK_STONE_BREAK, 1.0f, 0.8f);
            return;
        }
        if (slot == 2) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 160, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 1));
            player.getWorld().spawnParticle(Particle.DUST, player.getLocation().add(0, 1, 0), 60, 0.8, 1, 0.8, new Particle.DustOptions(Color.fromRGB(139, 92, 40), 1.5f));
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_PLACE, 1.0f, 1.2f);
            return;
        }
        Location center = player.getLocation();
        player.getWorld().playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.5f);
        areaDamage(player, center, 6.0, 8.0, target -> {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 10));
            target.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 40, 128));
            target.getWorld().spawnParticle(Particle.BLOCK, target.getLocation(), 20, 0.5, 0.2, 0.5, 0.0, Material.STONE.createBlockData());
        });
    }

    private void castWind(Player player, int slot) {
        if (slot == 1) {
            LivingEntity target = rayTarget(player, 20);
            trail(player, Particle.SWEEP_ATTACK, 20);
            if (target != null) {
                damage(player, target, 4.0);
            }
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 1.4f);
            return;
        }
        if (slot == 2) {
            Vector velocity = player.getLocation().getDirection().normalize().multiply(1.8).setY(0.25);
            player.setVelocity(velocity);
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 30, 4));
            player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation(), 40, 0.5, 0.5, 0.5, 0.15);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1.0f, 1.5f);
            return;
        }
        Location center = targetLocation(player, 14);
        for (int i = 0; i < 6; i++) {
            int tick = i * 10;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                player.getWorld().spawnParticle(Particle.CLOUD, center.clone().add(0, 1.5, 0), 80, 2, 1.5, 2, 0.15);
                areaDamage(player, center, 5.0, 3.0, target -> {
                    Vector pull = center.toVector().subtract(target.getLocation().toVector()).normalize().multiply(0.5).setY(0.25);
                    target.setVelocity(pull);
                });
            }, tick);
        }
        player.playSound(center, Sound.ENTITY_BREEZE_WIND_BURST, 1.0f, 0.8f);
    }

    private LivingEntity rayTarget(Player player, double range) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        RayTraceResult result = player.getWorld().rayTraceEntities(eye, direction, range, 0.7, entity -> entity instanceof LivingEntity && !entity.equals(player));
        if (result == null || !(result.getHitEntity() instanceof LivingEntity target)) {
            return null;
        }
        return target;
    }

    private Location targetLocation(Player player, double range) {
        return player.getEyeLocation().add(player.getEyeLocation().getDirection().normalize().multiply(range));
    }

    private void trail(Player player, Particle particle, double range) {
        World world = player.getWorld();
        Location start = player.getEyeLocation();
        Vector direction = start.getDirection().normalize();
        for (double distance = 1; distance <= range; distance += 1.2) {
            world.spawnParticle(particle, start.clone().add(direction.clone().multiply(distance)), 3, 0.08, 0.08, 0.08, 0.0);
        }
    }

    private void trailBlock(Player player, double range) {
        World world = player.getWorld();
        Location start = player.getEyeLocation();
        Vector direction = start.getDirection().normalize();
        for (double distance = 1; distance <= range; distance += 1.2) {
            world.spawnParticle(Particle.BLOCK, start.clone().add(direction.clone().multiply(distance)), 3, 0.08, 0.08, 0.08, 0.0, Material.STONE.createBlockData());
        }
    }

    private void igniteNearby(Player player) {
        Location location = player.getLocation();
        player.getWorld().spawnParticle(Particle.FLAME, location, 25, 0.7, 0.1, 0.7, 0.02);
        for (Entity entity : player.getNearbyEntities(1.8, 1.5, 1.8)) {
            if (entity instanceof LivingEntity target && !target.equals(player)) {
                target.setFireTicks(Math.max(target.getFireTicks(), 60));
                damage(player, target, 2.0);
            }
        }
    }

    private void areaDamage(Player player, Location center, double radius, double amount, TargetAction action) {
        for (Entity entity : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (entity instanceof LivingEntity target && !target.equals(player) && target.getLocation().distanceSquared(center) <= radius * radius) {
                damage(player, target, amount);
                action.apply(target);
            }
        }
    }

    private void cone(Player player, double range, double angle, TargetAction action) {
        Vector direction = player.getLocation().getDirection().normalize();
        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!(entity instanceof LivingEntity target) || target.equals(player)) {
                continue;
            }
            Vector toTarget = target.getLocation().toVector().subtract(player.getLocation().toVector());
            if (toTarget.lengthSquared() == 0) {
                continue;
            }
            if (Math.toDegrees(direction.angle(toTarget.normalize())) <= angle / 2.0) {
                action.apply(target);
            }
        }
    }

    private void damage(Player player, LivingEntity target, double amount) {
        double finalDamage = amount;
        if (target instanceof Player victim) {
            finalDamage *= elementService.damageMultiplier(player, victim);
        }
        target.damage(finalDamage, player);
        elementService.addMastery(player);
    }

    private boolean isCooling(Player player, int slot, int cooldownSeconds) {
        long now = System.currentTimeMillis();
        long expireAt = cooldowns.getOrDefault(player.getUniqueId(), Map.of()).getOrDefault(slot, 0L);
        if (expireAt <= now) {
            return false;
        }
        long remaining = (expireAt - now + 999) / 1000;
        player.sendMessage(ChatColor.RED + "技能冷却中，剩余 " + remaining + " 秒。");
        return true;
    }

    private void markCooldown(Player player, int slot) {
        PlayerElementData data = elementService.data(player);
        SkillInfo info = skillInfo(data.elementType(), slot);
        cooldowns.computeIfAbsent(player.getUniqueId(), uuid -> new HashMap<>())
                .put(slot, System.currentTimeMillis() + info.cooldownSeconds() * 1000L);
    }

    public record SkillInfo(String name, int cost, int cooldownSeconds) {
    }

    private interface TargetAction {
        void apply(LivingEntity entity);
    }
}
