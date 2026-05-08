package zlf.langrensha.model;

/**
 * 角色枚举，定义游戏中所有可能的角色
 */
public enum Role {
    WEREWOLF("狼人", false),
    WOLF_KING("狼王", false),
    SEER("预言家", true),
    WITCH("女巫", true),
    MIRACLE_MERCHANT("奇迹商人", true),
    VILLAGER("平民", true);

    private final String displayName;
    private final boolean goodSide;

    Role(String displayName, boolean goodSide) {
        this.displayName = displayName;
        this.goodSide = goodSide;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isGoodSide() {
        return goodSide;
    }

    /**
     * 判断是否为狼人阵营
     */
    public boolean isWolf() {
        return !goodSide;
    }
}
