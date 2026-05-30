package lengmc.elementalmaster.model;

public enum ElementRank {
    APPRENTICE("学徒", 1, "apprentice"),
    ADEPT("精通", 3, "adept"),
    EXPERT("专家", 5, "expert"),
    MASTER("大师", 7, "master"),
    GRANDMASTER("宗师", 10, "grandmaster");

    private final String displayName;
    private final int requiredLevel;
    private final String configKey;

    ElementRank(String displayName, int requiredLevel, String configKey) {
        this.displayName = displayName;
        this.requiredLevel = requiredLevel;
        this.configKey = configKey;
    }

    public String displayName() {
        return displayName;
    }

    public String configKey() {
        return configKey;
    }

    public static ElementRank fromLevel(int level) {
        ElementRank result = APPRENTICE;
        for (ElementRank rank : values()) {
            if (level >= rank.requiredLevel) {
                result = rank;
            }
        }
        return result;
    }
}
