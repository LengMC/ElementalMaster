package lengmc.elementalmaster.model;

import java.util.UUID;

public final class PlayerElementData {
    private final UUID uuid;
    private ElementType elementType;
    private int energy;
    private int level;
    private int mastery;
    private int kills;
    private int deaths;
    private int monsterKills;
    private int wins;

    public PlayerElementData(UUID uuid) {
        this.uuid = uuid;
        level = 1;
    }

    public UUID uuid() {
        return uuid;
    }

    public ElementType elementType() {
        return elementType;
    }

    public void elementType(ElementType elementType) {
        this.elementType = elementType;
    }

    public boolean hasElement() {
        return elementType != null;
    }

    public int energy() {
        return energy;
    }

    public void energy(int energy) {
        this.energy = energy;
    }

    public int level() {
        return level;
    }

    public void level(int level) {
        this.level = level;
    }

    public int mastery() {
        return mastery;
    }

    public void mastery(int mastery) {
        this.mastery = mastery;
    }

    public int kills() {
        return kills;
    }

    public void kills(int kills) {
        this.kills = kills;
    }

    public int deaths() {
        return deaths;
    }

    public void deaths(int deaths) {
        this.deaths = deaths;
    }

    public int monsterKills() {
        return monsterKills;
    }

    public void monsterKills(int monsterKills) {
        this.monsterKills = monsterKills;
    }

    public int wins() {
        return wins;
    }

    public void wins(int wins) {
        this.wins = wins;
    }

    public int score() {
        return wins * 10 + kills * 3 + monsterKills + level * 5;
    }
}
