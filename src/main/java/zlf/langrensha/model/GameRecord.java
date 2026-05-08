package zlf.langrensha.model;

/**
 * 游戏记录类
 */
public class GameRecord {
    private RecordType type;      // 记录类型
    private int playerSeat;       // 相关玩家座位号
    private String content;       // 记录内容
    private int dayNumber;        // 所属天数
    private boolean isPublic;     // 是否为公开信息

    /**
     * 记录类型枚举
     */
    public enum RecordType {
        SPEECH("发言"),
        VOTE("投票"),
        DEATH("出局"),
        SHERIFF_CAMPAIGN("竞选发言"),
        SHERIFF_VOTE("警长投票"),
        LAST_WORDS("遗言"),
        WOLF_EXPLODE("狼人自爆"),
        SYSTEM("系统信息");

        private final String displayName;

        RecordType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public GameRecord() {
    }

    public GameRecord(RecordType type, int playerSeat, String content, int dayNumber, boolean isPublic) {
        this.type = type;
        this.playerSeat = playerSeat;
        this.content = content;
        this.dayNumber = dayNumber;
        this.isPublic = isPublic;
    }

    // ===== getter/setter =====

    public RecordType getType() {
        return type;
    }

    public void setType(RecordType type) {
        this.type = type;
    }

    public int getPlayerSeat() {
        return playerSeat;
    }

    public void setPlayerSeat(int playerSeat) {
        this.playerSeat = playerSeat;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public int getDayNumber() {
        return dayNumber;
    }

    public void setDayNumber(int dayNumber) {
        this.dayNumber = dayNumber;
    }

    public boolean isPublic() {
        return isPublic;
    }

    public void setPublic(boolean isPublic) {
        this.isPublic = isPublic;
    }
}
