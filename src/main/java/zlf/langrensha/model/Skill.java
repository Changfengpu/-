package zlf.langrensha.model;

/**
 * 奇迹商人可赋予的技能枚举
 */
public enum Skill {
    SEER_CHECK("查验技能", "可以在夜晚查验一名玩家的身份"),
    WITCH_POISON("毒药技能", "可以在夜晚毒杀一名玩家"),
    GUARD_PROTECT("守护技能", "可以在夜晚守护一名玩家免受狼人袭击");

    private final String displayName;
    private final String description;

    Skill(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
