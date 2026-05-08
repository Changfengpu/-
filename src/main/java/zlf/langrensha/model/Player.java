package zlf.langrensha.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 玩家实体类
 */
public class Player {
    private int seatNumber;       // 座位号，1-10
    private Role role;            // 角色
    private boolean alive;        // 是否存活
    private boolean isHuman;      // 是否为人类玩家
    private boolean isSheriff;    // 是否为警长
    private Skill extraSkill;     // 奇迹商人赋予的额外技能，可为null
    private boolean extraSkillUsed; // 额外技能是否已使用
    private List<String> knownInfo; // 该玩家已知的私密信息列表

    public Player() {
        this.alive = true;
        this.isSheriff = false;
        this.extraSkillUsed = false;
        this.knownInfo = new ArrayList<>();
    }

    public Player(int seatNumber, Role role, boolean isHuman) {
        this();
        this.seatNumber = seatNumber;
        this.role = role;
        this.isHuman = isHuman;
    }

    // ===== getter/setter =====

    public int getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(int seatNumber) {
        this.seatNumber = seatNumber;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isAlive() {
        return alive;
    }

    public void setAlive(boolean alive) {
        this.alive = alive;
    }

    public boolean isHuman() {
        return isHuman;
    }

    public void setHuman(boolean human) {
        isHuman = human;
    }

    public boolean isSheriff() {
        return isSheriff;
    }

    public void setSheriff(boolean sheriff) {
        isSheriff = sheriff;
    }

    public Skill getExtraSkill() {
        return extraSkill;
    }

    public void setExtraSkill(Skill extraSkill) {
        this.extraSkill = extraSkill;
    }

    public boolean isExtraSkillUsed() {
        return extraSkillUsed;
    }

    public void setExtraSkillUsed(boolean extraSkillUsed) {
        this.extraSkillUsed = extraSkillUsed;
    }

    public List<String> getKnownInfo() {
        return knownInfo;
    }

    public void setKnownInfo(List<String> knownInfo) {
        this.knownInfo = knownInfo;
    }

    // ===== 便捷方法 =====

    /**
     * 是否拥有额外技能
     */
    public boolean hasExtraSkill() {
        return extraSkill != null;
    }

    /**
     * 是否拥有指定的额外技能
     */
    public boolean hasExtraSkill(Skill skill) {
        return extraSkill == skill;
    }

    /**
     * 添加已知信息
     */
    public void addKnownInfo(String info) {
        knownInfo.add(info);
    }

    @Override
    public String toString() {
        return seatNumber + "号玩家";
    }
}
