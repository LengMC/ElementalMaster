package lengmc.elementalmaster.model;

import org.bukkit.ChatColor;
import org.bukkit.Particle;

public enum ElementType {
    FIRE("火", ChatColor.RED, Particle.FLAME),
    WATER("水", ChatColor.AQUA, Particle.SPLASH),
    EARTH("土", ChatColor.GOLD, Particle.DUST),
    WIND("风", ChatColor.GREEN, Particle.CLOUD);

    private final String displayName;
    private final ChatColor color;
    private final Particle particle;

    ElementType(String displayName, ChatColor color, Particle particle) {
        this.displayName = displayName;
        this.color = color;
        this.particle = particle;
    }

    public String displayName() {
        return displayName;
    }

    public ChatColor color() {
        return color;
    }

    public Particle particle() {
        return particle;
    }

    public String coloredName() {
        return color + displayName + ChatColor.RESET;
    }

    public boolean counters(ElementType other) {
        return switch (this) {
            case FIRE -> other == WIND;
            case WIND -> other == EARTH;
            case EARTH -> other == WATER;
            case WATER -> other == FIRE;
        };
    }

    public static ElementType fromInput(String input) {
        String normalized = input.toLowerCase();
        return switch (normalized) {
            case "fire", "huo", "火" -> FIRE;
            case "water", "shui", "水" -> WATER;
            case "earth", "tu", "土" -> EARTH;
            case "wind", "feng", "风" -> WIND;
            default -> null;
        };
    }
}
