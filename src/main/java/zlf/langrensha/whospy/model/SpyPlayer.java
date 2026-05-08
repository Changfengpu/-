package zlf.langrensha.whospy.model;

/**
 * 谁是卧底游戏玩家
 */
public class SpyPlayer {
    private int seatNumber;       // 座位号，1-4
    private String word;          // 分配的词汇
    private boolean isSpy;        // 是否为卧底
    private String description;   // 玩家的描述
    private int voteTarget;       // 投票目标座位号，-1表示未投票
    private boolean isEliminated; // 是否已被淘汰

    public SpyPlayer() {
        this.voteTarget = -1;
        this.isEliminated = false;
    }

    public SpyPlayer(int seatNumber, String word, boolean isSpy) {
        this();
        this.seatNumber = seatNumber;
        this.word = word;
        this.isSpy = isSpy;
    }

    // ===== getter/setter =====

    public int getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(int seatNumber) {
        this.seatNumber = seatNumber;
    }

    public String getWord() {
        return word;
    }

    public void setWord(String word) {
        this.word = word;
    }

    public boolean isSpy() {
        return isSpy;
    }

    public void setSpy(boolean spy) {
        isSpy = spy;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getVoteTarget() {
        return voteTarget;
    }

    public void setVoteTarget(int voteTarget) {
        this.voteTarget = voteTarget;
    }

    public boolean isEliminated() {
        return isEliminated;
    }

    public void setEliminated(boolean eliminated) {
        isEliminated = eliminated;
    }

    @Override
    public String toString() {
        return seatNumber + "号玩家";
    }
}
