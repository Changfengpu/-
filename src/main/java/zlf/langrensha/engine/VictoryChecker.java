package zlf.langrensha.engine;

import zlf.langrensha.model.GameState;
import zlf.langrensha.model.Player;
import zlf.langrensha.model.Role;

/**
 * 胜负判定器
 */
public class VictoryChecker {

    /**
     * 检查结果记录
     */
    public record CheckResult(boolean gameOver, String winner, String reason) {}

    /**
     * 检查游戏是否结束
     * @return 检查结果
     */
    public CheckResult checkVictory(GameState state) {
        boolean allWolvesDead = state.getAliveWolves().isEmpty();
        if (allWolvesDead) {
            return new CheckResult(true, "good", "所有狼人已出局，好人阵营获胜！");
        }

        // 检查屠神：预言家+女巫+奇迹商人全部出局
        boolean seerDead = state.getAlivePlayerByRole(Role.SEER) == null;
        boolean witchDead = state.getAlivePlayerByRole(Role.WITCH) == null;
        boolean merchantDead = state.getAlivePlayerByRole(Role.MIRACLE_MERCHANT) == null;
        if (seerDead && witchDead && merchantDead) {
            return new CheckResult(true, "wolf", "所有神职角色已出局，狼人阵营屠神获胜！");
        }

        // 检查屠民：所有平民出局
        boolean allVillagersDead = state.getPlayers().stream()
                .filter(p -> p.getRole() == Role.VILLAGER)
                .noneMatch(Player::isAlive);
        if (allVillagersDead) {
            return new CheckResult(true, "wolf", "所有平民已出局，狼人阵营屠民获胜！");
        }

        return new CheckResult(false, null, null);
    }
}
