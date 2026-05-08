package zlf.langrensha.engine;

import zlf.langrensha.ai.AIDecisionMaker;
import zlf.langrensha.ai.DeepSeekClient;
import zlf.langrensha.model.*;
import zlf.langrensha.util.ConsoleUtil;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 游戏引擎主控制器
 */
public class GameEngine {

    private final DeepSeekClient deepSeekClient;
    private GameState state;
    private AIDecisionMaker aiDecisionMaker;
    private NightPhaseManager nightPhaseManager;
    private DayPhaseManager dayPhaseManager;
    private SheriffElection sheriffElection;
    private VictoryChecker victoryChecker;

    private static final int TOTAL_PLAYERS = 10;

    public GameEngine(DeepSeekClient deepSeekClient) {
        this.deepSeekClient = deepSeekClient;
    }

    /**
     * 启动游戏
     */
    public void startGame() {
        ConsoleUtil.printHeader("🐺 狼人杀 - 奇迹商人板 🐺");
        ConsoleUtil.printInfo("板子配置: 1狼王 + 2狼人 + 1预言家 + 1女巫 + 1奇迹商人 + 4平民（共10人）");
        ConsoleUtil.printDivider();

        // 1. 初始化
        initializeGame();

        // 2. 主游戏循环
        gameLoop();

        // 3. 游戏结束
        endGame();
    }

    // ==================== 初始化 ====================

    private void initializeGame() {
        state = new GameState();

        // 选择人类玩家座位号
        ConsoleUtil.printInfo("请选择你的座位号（1-10）：");
        int humanSeat = ConsoleUtil.readIntInput("座位号: ", 1, TOTAL_PLAYERS);

        // 抢身份环节
        Role selectedRole = selectRolePhase(humanSeat);

        // 分配角色
        List<Role> roles = assignRoles(selectedRole, humanSeat);

        // 创建玩家
        List<Player> players = new ArrayList<>();
        for (int i = 1; i <= TOTAL_PLAYERS; i++) {
            boolean isHuman = (i == humanSeat);
            Player player = new Player(i, roles.get(i - 1), isHuman);
            players.add(player);
        }
        state.setPlayers(players);

        // 展示人类玩家的角色
        Player humanPlayer = state.getHumanPlayer();
        ConsoleUtil.printDivider();
        ConsoleUtil.printInfo("🎭 你是 " + humanSeat + " 号玩家");
        ConsoleUtil.printInfo("🎭 你的角色是【" + humanPlayer.getRole().getDisplayName() + "】");

        // 如果是狼人阵营，展示队友
        if (humanPlayer.getRole().isWolf()) {
            ConsoleUtil.printInfo("你的狼人队友：");
            for (Player p : state.getAliveWolves()) {
                if (p.getSeatNumber() != humanSeat) {
                    ConsoleUtil.printInfo("  " + p.getSeatNumber() + "号 - " + p.getRole().getDisplayName());
                }
            }
        }

        ConsoleUtil.printDivider();
        ConsoleUtil.waitForEnter();

        // 初始化各管理器
        aiDecisionMaker = new AIDecisionMaker(deepSeekClient);
        victoryChecker = new VictoryChecker();
        sheriffElection = new SheriffElection(aiDecisionMaker);
        nightPhaseManager = new NightPhaseManager(aiDecisionMaker);
        dayPhaseManager = new DayPhaseManager(aiDecisionMaker, sheriffElection, victoryChecker, nightPhaseManager);
    }

    /**
     * 抢身份环节：从随机抽取的3个非平民身份中选择一个
     *
     * @param humanSeat 人类玩家座位号
     * @return 玩家选择的角色
     */
    private Role selectRolePhase(int humanSeat) {
        ConsoleUtil.printHeader("🎯 抢身份环节 🎯");
        ConsoleUtil.printInfo("系统将从非平民身份中随机抽取3个身份供你选择");
        ConsoleUtil.printInfo("注意：选择的身份将唯一，不会出现重复身份");
        ConsoleUtil.printDivider();

        // 所有非平民身份
        List<Role> nonVillagerRoles = new ArrayList<>(List.of(
                Role.WOLF_KING,
                Role.WEREWOLF,
                Role.WEREWOLF,
                Role.SEER,
                Role.WITCH,
                Role.MIRACLE_MERCHANT
        ));

        // 随机打乱并抽取3个
        Collections.shuffle(nonVillagerRoles);
        List<Role> selectedRoles = nonVillagerRoles.subList(0, 3);

        // 展示选项
        ConsoleUtil.printInfo("请从以下3个身份中选择一个：");
        for (int i = 0; i < selectedRoles.size(); i++) {
            Role role = selectedRoles.get(i);
            String sideInfo = role.isGoodSide() ? "🛡 好人阵营" : "🐺 狼人阵营";
            ConsoleUtil.printInfo(String.format("  %d. %s (%s)", i + 1, role.getDisplayName(), sideInfo));
        }
        ConsoleUtil.printDivider();

        // 玩家选择
        int choice = ConsoleUtil.readIntInput("请输入选择的序号（1-3）: ", 1, 3);
        Role chosenRole = selectedRoles.get(choice - 1);

        ConsoleUtil.printInfo("你选择了【" + chosenRole.getDisplayName() + "】");
        ConsoleUtil.printDivider();
        ConsoleUtil.waitForEnter();

        return chosenRole;
    }

    /**
     * 分配角色，确保玩家选择的身份在正确的座位上且不重复
     *
     * @param selectedRole 玩家选择的角色
     * @param humanSeat    人类玩家的座位号
     * @return 分配好的角色列表（按座位号1-10排序）
     */
    private List<Role> assignRoles(Role selectedRole, int humanSeat) {
        // 初始化10个座位的角色列表
        List<Role> roles = new ArrayList<>(Collections.nCopies(TOTAL_PLAYERS, null));

        // 将玩家选择的角色放在对应的座位位置（座位号-1 = 索引）
        roles.set(humanSeat - 1, selectedRole);

        // 剩余9个角色从完整角色池中移除已选角色后随机分配
        List<Role> fullRolePool = new ArrayList<>(List.of(
                Role.WOLF_KING,
                Role.WEREWOLF, Role.WEREWOLF,
                Role.SEER,
                Role.WITCH,
                Role.MIRACLE_MERCHANT,
                Role.VILLAGER, Role.VILLAGER, Role.VILLAGER, Role.VILLAGER
        ));

        // 从池中移除已选择的角色（只移除一个实例）
        fullRolePool.remove(selectedRole);

        // 打乱剩余角色
        Collections.shuffle(fullRolePool);

        // 将剩余角色填充到空位中
        int poolIndex = 0;
        for (int i = 0; i < TOTAL_PLAYERS; i++) {
            if (roles.get(i) == null) {
                roles.set(i, fullRolePool.get(poolIndex));
                poolIndex++;
            }
        }

        return roles;
    }

    // ==================== 主循环 ====================

    private void gameLoop() {
        while (true) {
            // 夜晚
            state.setNight(true);
            NightPhaseManager.NightResult nightResult = nightPhaseManager.processNight(state);

            // 检查胜负
            VictoryChecker.CheckResult checkAfterNight = victoryChecker.checkVictory(state);
            if (checkAfterNight.gameOver()) {
                break;
            }

            // 白天
            state.setNight(false);
            DayPhaseManager.DayResult dayResult = dayPhaseManager.processDay(state, nightResult.deadSeats(), nightResult);

            // 检查胜负
            VictoryChecker.CheckResult checkAfterDay = victoryChecker.checkVictory(state);
            if (checkAfterDay.gameOver()) {
                break;
            }

            // 如果狼人自爆，直接进入下一夜
            if (dayResult.wolfExploded()) {
                state.setDayNumber(state.getDayNumber() + 1);
                continue;
            }

            // 进入下一天
            state.setDayNumber(state.getDayNumber() + 1);
        }
    }

    // ==================== 游戏结束 ====================

    private void endGame() {
        VictoryChecker.CheckResult result = victoryChecker.checkVictory(state);

        ConsoleUtil.printHeader("🏆 游戏结束 🏆");
        ConsoleUtil.printInfo(result.reason());
        ConsoleUtil.printDivider();

        // 公布所有玩家身份
        ConsoleUtil.printInfo("所有玩家身份揭示：");
        for (Player player : state.getPlayers()) {
            String status = player.isAlive() ? "✔ 存活" : "✘ 出局";
            String humanMark = player.isHuman() ? " [你]" : "";
            ConsoleUtil.printInfo(String.format("  %d号 - %s - %s%s",
                    player.getSeatNumber(),
                    player.getRole().getDisplayName(),
                    status,
                    humanMark));
        }

        ConsoleUtil.printDivider();
        
        // 打印游戏复盘
        ReviewGenerator reviewGenerator = new ReviewGenerator(state);
        reviewGenerator.printReview();
        
        // 游戏统计
        int totalNights = state.getDayNumber();
        int totalDeaths = (int) state.getPlayers().stream().filter(p -> !p.isAlive()).count();
        ConsoleUtil.printInfo("游戏持续了 " + totalNights + " 天");
        ConsoleUtil.printInfo("共有 " + totalDeaths + " 名玩家出局");

        // 判断人类玩家胜负
        Player humanPlayer = state.getHumanPlayer();
        if (humanPlayer != null) {
            boolean humanWon = (humanPlayer.getRole().isGoodSide() && "good".equals(result.winner()))
                    || (humanPlayer.getRole().isWolf() && "wolf".equals(result.winner()));
            ConsoleUtil.printDivider();
            if (humanWon) {
                ConsoleUtil.printInfo("🎉 恭喜你，你所在的阵营获胜了！");
            } else {
                ConsoleUtil.printInfo("💀 很遗憾，你所在的阵营失败了...");
            }
        }
    }
}
