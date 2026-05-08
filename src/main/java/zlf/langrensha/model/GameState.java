package zlf.langrensha.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 游戏全局状态类
 */
public class GameState {
    private List<Player> players;              // 所有玩家列表
    private int dayNumber;                     // 当前天数，从1开始
    private boolean isNight;                   // 是否为夜晚
    private List<GameRecord> records;          // 所有记录
    private boolean sheriffElected;            // 是否已选出警长
    private int sheriffSeat;                   // 警长座位号，-1表示无警长
    private boolean merchantUsedSkill;         // 奇迹商人是否已使用技能
    private int merchantTarget;               // 奇迹商人赋予技能的目标座位号，-1表示未使用
    private Skill merchantGivenSkill;         // 奇迹商人赋予的技能类型
    private boolean witchHasAntidote;         // 女巫是否有解药
    private boolean witchHasPoison;           // 女巫是否有毒药
    private int guardLastProtected;           // 守卫上一夜守护的目标，-1表示无

    public GameState() {
        this.players = new ArrayList<>();
        this.dayNumber = 1;
        this.isNight = true;
        this.records = new ArrayList<>();
        this.sheriffElected = false;
        this.sheriffSeat = -1;
        this.merchantUsedSkill = false;
        this.merchantTarget = -1;
        this.merchantGivenSkill = null;
        this.witchHasAntidote = true;
        this.witchHasPoison = true;
        this.guardLastProtected = -1;
    }

    // ===== 业务方法 =====

    /**
     * 获取所有存活玩家
     */
    public List<Player> getAlivePlayers() {
        return players.stream()
                .filter(Player::isAlive)
                .collect(Collectors.toList());
    }

    /**
     * 按座位号排序获取存活玩家
     */
    public List<Player> getAlivePlayersBySeat() {
        return players.stream()
                .filter(Player::isAlive)
                .sorted(Comparator.comparingInt(Player::getSeatNumber))
                .collect(Collectors.toList());
    }

    /**
     * 根据座位号获取玩家
     */
    public Player getPlayerBySeat(int seat) {
        return players.stream()
                .filter(p -> p.getSeatNumber() == seat)
                .findFirst()
                .orElse(null);
    }

    /**
     * 获取存活的狼人列表
     */
    public List<Player> getAliveWolves() {
        return players.stream()
                .filter(Player::isAlive)
                .filter(p -> p.getRole().isWolf())
                .collect(Collectors.toList());
    }

    /**
     * 获取存活的好人列表
     */
    public List<Player> getAliveGoodPlayers() {
        return players.stream()
                .filter(Player::isAlive)
                .filter(p -> p.getRole().isGoodSide())
                .collect(Collectors.toList());
    }

    /**
     * 获取警长玩家（可能为null）
     */
    public Player getSheriff() {
        if (sheriffSeat == -1) return null;
        return players.stream()
                .filter(Player::isSheriff)
                .findFirst()
                .orElse(null);
    }

    /**
     * 添加记录
     */
    public void addRecord(GameRecord record) {
        records.add(record);
    }

    /**
     * 获取所有公开记录（发言、投票、出局信息）
     */
    public List<GameRecord> getPublicRecords() {
        return records.stream()
                .filter(GameRecord::isPublic)
                .collect(Collectors.toList());
    }

    /**
     * 获取指定天数的记录
     */
    public List<GameRecord> getRecordsByDay(int day) {
        return records.stream()
                .filter(r -> r.getDayNumber() == day)
                .collect(Collectors.toList());
    }

    /**
     * 判断某座位号玩家是否存活
     */
    public boolean isAlive(int seatNumber) {
        Player player = getPlayerBySeat(seatNumber);
        return player != null && player.isAlive();
    }

    /**
     * 获取人类玩家
     */
    public Player getHumanPlayer() {
        return players.stream()
                .filter(Player::isHuman)
                .findFirst()
                .orElse(null);
    }

    /**
     * 获取指定角色的存活玩家
     */
    public Player getAlivePlayerByRole(Role role) {
        return players.stream()
                .filter(Player::isAlive)
                .filter(p -> p.getRole() == role)
                .findFirst()
                .orElse(null);
    }

    /**
     * 获取拥有指定额外技能的存活玩家
     */
    public Player getAlivePlayerWithExtraSkill(Skill skill) {
        return players.stream()
                .filter(Player::isAlive)
                .filter(p -> p.hasExtraSkill(skill))
                .findFirst()
                .orElse(null);
    }

    // ===== getter/setter =====

    public List<Player> getPlayers() {
        return players;
    }

    public void setPlayers(List<Player> players) {
        this.players = players;
    }

    public int getDayNumber() {
        return dayNumber;
    }

    public void setDayNumber(int dayNumber) {
        this.dayNumber = dayNumber;
    }

    public boolean isNight() {
        return isNight;
    }

    public void setNight(boolean night) {
        isNight = night;
    }

    public List<GameRecord> getRecords() {
        return records;
    }

    public void setRecords(List<GameRecord> records) {
        this.records = records;
    }

    public boolean isSheriffElected() {
        return sheriffElected;
    }

    public void setSheriffElected(boolean sheriffElected) {
        this.sheriffElected = sheriffElected;
    }

    public int getSheriffSeat() {
        return sheriffSeat;
    }

    public void setSheriffSeat(int sheriffSeat) {
        this.sheriffSeat = sheriffSeat;
    }

    public boolean isMerchantUsedSkill() {
        return merchantUsedSkill;
    }

    public void setMerchantUsedSkill(boolean merchantUsedSkill) {
        this.merchantUsedSkill = merchantUsedSkill;
    }

    public int getMerchantTarget() {
        return merchantTarget;
    }

    public void setMerchantTarget(int merchantTarget) {
        this.merchantTarget = merchantTarget;
    }

    public Skill getMerchantGivenSkill() {
        return merchantGivenSkill;
    }

    public void setMerchantGivenSkill(Skill merchantGivenSkill) {
        this.merchantGivenSkill = merchantGivenSkill;
    }

    public boolean isWitchHasAntidote() {
        return witchHasAntidote;
    }

    public void setWitchHasAntidote(boolean witchHasAntidote) {
        this.witchHasAntidote = witchHasAntidote;
    }

    public boolean isWitchHasPoison() {
        return witchHasPoison;
    }

    public void setWitchHasPoison(boolean witchHasPoison) {
        this.witchHasPoison = witchHasPoison;
    }

    public int getGuardLastProtected() {
        return guardLastProtected;
    }

    public void setGuardLastProtected(int guardLastProtected) {
        this.guardLastProtected = guardLastProtected;
    }
}
