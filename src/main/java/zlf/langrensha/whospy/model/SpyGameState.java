package zlf.langrensha.whospy.model;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 谁是卧底游戏状态
 */
public class SpyGameState {
    private List<SpyPlayer> players;         // 所有玩家列表
    private String civilianWord;             // 平民词汇
    private String spyWord;                  // 卧底词汇
    private int currentRound;                // 当前轮次
    private List<String> descriptionHistory; // 描述历史记录
    private boolean gameOver;                // 游戏是否结束
    private String winner;                   // 获胜方："civilian" 或 "spy"

    public SpyGameState() {
        this.players = new ArrayList<>();
        this.currentRound = 1;
        this.descriptionHistory = new ArrayList<>();
        this.gameOver = false;
        this.winner = null;
    }

    // ===== 业务方法 =====

    /**
     * 获取所有存活玩家
     */
    public List<SpyPlayer> getAlivePlayers() {
        return players.stream()
                .filter(p -> !p.isEliminated())
                .collect(Collectors.toList());
    }

    /**
     * 按座位号排序获取存活玩家
     */
    public List<SpyPlayer> getAlivePlayersBySeat() {
        return players.stream()
                .filter(p -> !p.isEliminated())
                .sorted((p1, p2) -> Integer.compare(p1.getSeatNumber(), p2.getSeatNumber()))
                .collect(Collectors.toList());
    }

    /**
     * 根据座位号获取玩家
     */
    public SpyPlayer getPlayerBySeat(int seat) {
        return players.stream()
                .filter(p -> p.getSeatNumber() == seat)
                .findFirst()
                .orElse(null);
    }

    /**
     * 获取卧底玩家
     */
    public SpyPlayer getSpy() {
        return players.stream()
                .filter(SpyPlayer::isSpy)
                .findFirst()
                .orElse(null);
    }

    /**
     * 获取所有平民玩家
     */
    public List<SpyPlayer> getCivilians() {
        return players.stream()
                .filter(p -> !p.isSpy())
                .collect(Collectors.toList());
    }

    /**
     * 添加描述历史
     */
    public void addDescriptionHistory(String description) {
        descriptionHistory.add(description);
    }

    /**
     * 获取格式化的描述历史
     */
    public String getFormattedDescriptionHistory() {
        if (descriptionHistory.isEmpty()) {
            return "暂无发言";
        }
        return String.join("\n", descriptionHistory);
    }

    // ===== getter/setter =====

    public List<SpyPlayer> getPlayers() {
        return players;
    }

    public void setPlayers(List<SpyPlayer> players) {
        this.players = players;
    }

    public String getCivilianWord() {
        return civilianWord;
    }

    public void setCivilianWord(String civilianWord) {
        this.civilianWord = civilianWord;
    }

    public String getSpyWord() {
        return spyWord;
    }

    public void setSpyWord(String spyWord) {
        this.spyWord = spyWord;
    }

    public int getCurrentRound() {
        return currentRound;
    }

    public void setCurrentRound(int currentRound) {
        this.currentRound = currentRound;
    }

    public List<String> getDescriptionHistory() {
        return descriptionHistory;
    }

    public void setDescriptionHistory(List<String> descriptionHistory) {
        this.descriptionHistory = descriptionHistory;
    }

    public boolean isGameOver() {
        return gameOver;
    }

    public void setGameOver(boolean gameOver) {
        this.gameOver = gameOver;
    }

    public String getWinner() {
        return winner;
    }

    public void setWinner(String winner) {
        this.winner = winner;
    }
}
