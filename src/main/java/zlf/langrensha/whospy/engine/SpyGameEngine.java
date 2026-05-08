package zlf.langrensha.whospy.engine;

import zlf.langrensha.ai.DeepSeekClient;
import zlf.langrensha.util.ConsoleUtil;
import zlf.langrensha.whospy.ai.SpyAIDecisionMaker;
import zlf.langrensha.whospy.model.SpyGameState;
import zlf.langrensha.whospy.model.SpyPlayer;

import java.util.*;

/**
 * 谁是卧底游戏引擎
 */
public class SpyGameEngine {

    private final DeepSeekClient deepSeekClient;
    private SpyGameState gameState;
    private SpyAIDecisionMaker aiDecisionMaker;

    private static final int TOTAL_PLAYERS = 4;

    public SpyGameEngine(DeepSeekClient deepSeekClient) {
        this.deepSeekClient = deepSeekClient;
    }

    /**
     * 启动游戏
     */
    public void startGame() {
        ConsoleUtil.printHeader("🕵️ 谁是卧底 🕵️");

        // 1. 初始化游戏
        initializeGame();

        // 2. 进行游戏
        playGame();

        // 3. 游戏结束
        endGame();
    }

    /**
     * 初始化游戏
     */
    private void initializeGame() {
        gameState = new SpyGameState();

        // 获取用户输入的词汇
        ConsoleUtil.printInfo("请输入平民词汇：");
        String civilianWord = ConsoleUtil.readStringInput("平民词汇: ");

        ConsoleUtil.printInfo("请输入卧底词汇：");
        String spyWord = ConsoleUtil.readStringInput("卧底词汇: ");

        gameState.setCivilianWord(civilianWord);
        gameState.setSpyWord(spyWord);

        ConsoleUtil.printDivider();
        ConsoleUtil.printInfo("词汇已设置，开始分配身份...");

        // 分配词汇和身份
        assignWordsAndIdentities();

        // 初始化AI决策器
        aiDecisionMaker = new SpyAIDecisionMaker(deepSeekClient);

        ConsoleUtil.printDivider();
        ConsoleUtil.printInfo("身份分配完成！4位玩家已就位");
        ConsoleUtil.printInfo("游戏即将开始...");
        ConsoleUtil.printDivider();
        ConsoleUtil.waitForEnter();
    }

    /**
     * 分配词汇和身份
     */
    private void assignWordsAndIdentities() {
        // 创建4个玩家，3个平民词，1个卧底词
        List<String> words = new ArrayList<>();
        words.add(gameState.getCivilianWord());
        words.add(gameState.getCivilianWord());
        words.add(gameState.getCivilianWord());
        words.add(gameState.getSpyWord());

        // 随机打乱
        Collections.shuffle(words);

        // 随机选择卧底位置
        int spyIndex = words.indexOf(gameState.getSpyWord());

        // 创建玩家
        List<SpyPlayer> players = new ArrayList<>();
        for (int i = 0; i < TOTAL_PLAYERS; i++) {
            int seatNumber = i + 1;
            String word = words.get(i);
            boolean isSpy = (i == spyIndex);
            SpyPlayer player = new SpyPlayer(seatNumber, word, isSpy);
            players.add(player);
        }

        // 再次随机打乱玩家顺序
        Collections.shuffle(players);

        // 重新分配座位号
        for (int i = 0; i < players.size(); i++) {
            players.get(i).setSeatNumber(i + 1);
        }

        gameState.setPlayers(players);
    }

    /**
     * 进行游戏
     */
    private void playGame() {
        // 进行两轮描述
        for (int round = 1; round <= 2; round++) {
            gameState.setCurrentRound(round);
            ConsoleUtil.printHeader("第 " + round + " 轮描述");

            // 获取存活的玩家并按座位号排序
            List<SpyPlayer> alivePlayers = gameState.getAlivePlayersBySeat();

            // 每个玩家依次描述
            for (SpyPlayer player : alivePlayers) {
                ConsoleUtil.printInfo(player.getSeatNumber() + "号玩家正在思考...");

                // AI生成描述
                String description = aiDecisionMaker.generateDescription(player, gameState, round);
                player.setDescription(description);

                // 记录描述历史
                String record = player.getSeatNumber() + "号玩家：" + description;
                gameState.addDescriptionHistory(record);

                // 显示描述
                ConsoleUtil.printSpeech(player.getSeatNumber(), description);
                System.out.println();
            }

            ConsoleUtil.printDivider();
            if (round < 2) {
                ConsoleUtil.printInfo("第一轮描述结束，进入第二轮...");
                ConsoleUtil.waitForEnter();
            }
        }

        // 投票环节
        ConsoleUtil.printHeader("🗳️ 投票环节 🗳️");
        ConsoleUtil.printInfo("所有描述已完成，开始投票...");
        ConsoleUtil.printDivider();

        conductVoting();
    }

    /**
     * 进行投票
     */
    private void conductVoting() {
        List<SpyPlayer> alivePlayers = gameState.getAlivePlayersBySeat();
        Map<Integer, Integer> voteCount = new HashMap<>(); // 座位号 -> 得票数

        // 初始化票数统计
        for (SpyPlayer player : alivePlayers) {
            voteCount.put(player.getSeatNumber(), 0);
        }

        // 每个玩家投票
        for (SpyPlayer voter : alivePlayers) {
            ConsoleUtil.printInfo(voter.getSeatNumber() + "号玩家正在投票...");

            int voteTarget = aiDecisionMaker.generateVote(voter, gameState);
            voter.setVoteTarget(voteTarget);

            if (voteTarget != -1) {
                voteCount.put(voteTarget, voteCount.getOrDefault(voteTarget, 0) + 1);
                ConsoleUtil.printVote(voter.getSeatNumber(), voteTarget);
            } else {
                ConsoleUtil.printWarning(voter.getSeatNumber() + "号玩家弃权");
            }
        }

        ConsoleUtil.printDivider();

        // 统计投票结果
        displayVoteResults(voteCount);

        // 判断得票最多的玩家
        int maxVotes = 0;
        int eliminatedSeat = -1;
        boolean tie = false;

        for (Map.Entry<Integer, Integer> entry : voteCount.entrySet()) {
            if (entry.getValue() > maxVotes) {
                maxVotes = entry.getValue();
                eliminatedSeat = entry.getKey();
                tie = false;
            } else if (entry.getValue() == maxVotes) {
                tie = true;
            }
        }

        // 处理平票情况
        if (tie) {
            ConsoleUtil.printInfo("出现平票，无人出局！");
            ConsoleUtil.printInfo("卧底仍然隐藏，平民需要继续观察...");
            // 简单处理：平票则游戏继续，这里直接结束游戏判平民失败
            gameState.setGameOver(true);
            gameState.setWinner("spy");
        } else {
            // 淘汰得票最多的玩家
            SpyPlayer eliminated = gameState.getPlayerBySeat(eliminatedSeat);
            if (eliminated != null) {
                eliminated.setEliminated(true);
                ConsoleUtil.printDeath(eliminatedSeat, "投票出局");

                // 判断胜负
                if (eliminated.isSpy()) {
                    ConsoleUtil.printDivider();
                    ConsoleUtil.printInfo("🎉 卧底被找出！平民获胜！");
                    gameState.setGameOver(true);
                    gameState.setWinner("civilian");
                } else {
                    ConsoleUtil.printDivider();
                    ConsoleUtil.printInfo("💀 出局的是平民！卧底获胜！");
                    gameState.setGameOver(true);
                    gameState.setWinner("spy");
                }
            }
        }
    }

    /**
     * 显示投票结果
     */
    private void displayVoteResults(Map<Integer, Integer> voteCount) {
        ConsoleUtil.printInfo("投票结果统计：");
        for (Map.Entry<Integer, Integer> entry : voteCount.entrySet()) {
            int seat = entry.getKey();
            int votes = entry.getValue();
            String bar = "█".repeat(votes);
            ConsoleUtil.printInfo(String.format("  %d号玩家: %d票 %s", seat, votes, bar));
        }
        ConsoleUtil.printDivider();
    }

    /**
     * 游戏结束
     */
    private void endGame() {
        ConsoleUtil.printHeader("🏆 游戏结束 🏆");

        if ("civilian".equals(gameState.getWinner())) {
            ConsoleUtil.printInfo("🎊 恭喜！平民阵营获胜！");
            ConsoleUtil.printInfo("卧底被成功找出！");
        } else if ("spy".equals(gameState.getWinner())) {
            ConsoleUtil.printInfo("🕵️ 卧底阵营获胜！");
            ConsoleUtil.printInfo("卧底成功隐藏到了最后！");
        } else {
            ConsoleUtil.printInfo("游戏异常结束");
        }

        ConsoleUtil.printDivider();

        // 公布所有玩家身份
        ConsoleUtil.printInfo("玩家身份揭示：");
        for (SpyPlayer player : gameState.getPlayers()) {
            String identity = player.isSpy() ? "🕵️ 卧底" : "👤 平民";
            String word = player.getWord();
            String status = player.isEliminated() ? "✘ 出局" : "✔ 存活";
            ConsoleUtil.printInfo(String.format("  %d号 - %s - 词汇：%s - %s",
                    player.getSeatNumber(),
                    identity,
                    word,
                    status));
        }

        ConsoleUtil.printDivider();
        ConsoleUtil.printInfo("平民词汇：" + gameState.getCivilianWord());
        ConsoleUtil.printInfo("卧底词汇：" + gameState.getSpyWord());
        ConsoleUtil.printDivider();

        // 显示完整发言记录
        ConsoleUtil.printInfo("完整发言记录：");
        System.out.println(gameState.getFormattedDescriptionHistory());
        ConsoleUtil.printDivider();
    }
}
