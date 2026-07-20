package lengmc.elementalmaster.listener;

import lengmc.elementalmaster.model.ElementType;
import lengmc.elementalmaster.model.PlayerElementData;
import lengmc.elementalmaster.service.ArenaService;
import lengmc.elementalmaster.service.ElementService;
import lengmc.elementalmaster.service.TrialService;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.concurrent.ThreadLocalRandom;

public final class CombatListener implements Listener {
    private final ElementService elementService;
    private final ArenaService arenaService;
    private final TrialService trialService;

    public CombatListener(ElementService elementService, ArenaService arenaService, TrialService trialService) {
        this.elementService = elementService;
        this.arenaService = arenaService;
        this.trialService = trialService;
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player attacker && event.getEntity() instanceof Player victim && !arenaService.canDamage(attacker, victim)) {
            event.setCancelled(true);
            return;
        }
        if (event.getDamager() instanceof Player attacker && event.getEntity() instanceof Player victim) {
            event.setDamage(event.getDamage() * elementService.damageMultiplier(attacker, victim));
            elementService.addMastery(attacker);
            applyDefenderPassive(attacker, victim);
        }
        if (event.getDamager() instanceof Player attacker && event.getEntity() instanceof Monster) {
            elementService.addMastery(attacker);
        }
        if (event.getEntity() instanceof Player victim) {
            applySelfPassive(victim);
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        if (trialService.handleDeath(event)) {
            return;
        }
        Player killer = event.getEntity().getKiller();
        if (event.getEntity() instanceof Player victim) {
            arenaService.handleDeath(victim, killer);
        }
        if (killer == null) {
            return;
        }
        int amount = event.getEntity() instanceof Player
                ? 30
                : event.getEntity() instanceof Monster ? 10 : 0;
        if (amount > 0) {
            elementService.restoreEnergy(killer, amount);
            elementService.recordKill(killer, event.getEntity() instanceof Player);
        }
        if (event.getEntity() instanceof Player victim) {
            elementService.recordDeath(victim);
        }
    }

    private void applyDefenderPassive(Player attacker, Player victim) {
        PlayerElementData victimData = elementService.data(victim);
        if (!victimData.hasElement() || victimData.level() < 5) {
            return;
        }
        if (victimData.elementType() == ElementType.FIRE && attacker.getLocation().distanceSquared(victim.getLocation()) <= 9) {
            attacker.setFireTicks(Math.max(attacker.getFireTicks(), 60));
        }
    }

    private void applySelfPassive(Player victim) {
        PlayerElementData data = elementService.data(victim);
        if (!data.hasElement() || data.level() < 5) {
            return;
        }
        if (data.elementType() == ElementType.WATER && ThreadLocalRandom.current().nextDouble() < 0.2) {
            victim.setHealth(Math.min(maxHealth(victim), victim.getHealth() + 5.0));
        }
        if (data.elementType() == ElementType.EARTH) {
            victim.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60, 0));
        }
        if (data.elementType() == ElementType.WIND) {
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 0));
        }
    }

    private double maxHealth(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        return attribute == null ? 20.0 : attribute.getValue();
    }
}
