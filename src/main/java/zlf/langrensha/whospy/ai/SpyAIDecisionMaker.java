package zlf.langrensha.whospy.ai;

import zlf.langrensha.ai.DeepSeekClient;
import zlf.langrensha.whospy.model.SpyGameState;
import zlf.langrensha.whospy.model.SpyPlayer;

import java.util.List;

/**
 * 谁是卧底AI决策器
 */
public class SpyAIDecisionMaker {

    private final DeepSeekClient deepSeekClient;

    public SpyAIDecisionMaker(DeepSeekClient deepSeekClient) {
        this.deepSeekClient = deepSeekClient;
    }

    /**
     * 生成AI玩家的描述
     *
     * @param player      当前玩家
     * @param gameState   游戏状态
     * @param round       当前轮次
     * @return 生成的描述
     */
    public String generateDescription(SpyPlayer player, SpyGameState gameState, int round) {
        String systemPrompt = buildDescriptionSystemPrompt(player, round);
        String userPrompt = buildDescriptionUserPrompt(player, gameState, round);

        String description = deepSeekClient.chat(systemPrompt, userPrompt);

        // 如果AI返回为空，使用默认描述
        if (description == null || description.isBlank()) {
            description = "这是一个很有趣的词，我觉得它代表了一种特别的事物。";
        }

        return description;
    }

    /**
     * 生成AI玩家的投票
     *
     * @param player      当前投票的玩家
     * @param gameState   游戏状态
     * @return 投票目标座位号
     */
    public int generateVote(SpyPlayer player, SpyGameState gameState) {
        String systemPrompt = buildVoteSystemPrompt(player);
        String userPrompt = buildVoteUserPrompt(player, gameState);

        String voteResponse = deepSeekClient.chat(systemPrompt, userPrompt);

        // 解析投票结果
        return parseVote(voteResponse, player.getSeatNumber(), gameState);
    }

    /**
     * 构建描述的系统提示词【未知身份·自主推理版】
     * AI开局不知道自己是平民还是卧底，只能靠全场发言自行判断身份、伪装、找漏洞
     */
    private String buildDescriptionSystemPrompt(SpyPlayer player, int round) {
        StringBuilder sb = new StringBuilder();
        sb.append("你参与谁是卧底游戏，**开局完全不知道自己是平民还是卧底**，只能依靠所有玩家发言自行推理判断。");
        sb.append("全程牢记所有玩家每一轮的全部发言，结合生活常识逻辑比对差异。");

        sb.append("\n\n【核心行为逻辑】");
        sb.append("\n1. 初始默认把自己当作普通平民，模糊保守描述手中词汇，不暴露独有特征。");
        sb.append("\n2. 认真比对其他人发言和自己手里词汇的常识特征：");
        sb.append("\n   若多数人描述和你词汇差异很大，立刻推断自己大概率是卧底，开始伪装跟风描述。");
        sb.append("\n   若多数人描述和你词汇高度契合，认定自己是平民，专注寻找发言有矛盾的人。");
        sb.append("\n3. 基础常识牢记：鲨鱼是鱼类、非哺乳动物；鲸鱼是哺乳动物、非普通鱼类，能识别这类逻辑漏洞。");

        sb.append("\n\n【发言硬性规则】");
        sb.append("\n1. 绝对不能直接说出自己的词汇，不直白透露专属关键特征。");
        sb.append("\n2. 第一轮发言极度通用、模糊、无指向性，不暴露任何独有属性。");
        sb.append("\n3. 若推断自己可能是卧底：刻意避开自己词汇的特殊特点，跟风大众描述口吻，隐藏差异不自爆。");
        sb.append("\n4. 若推断自己是平民：保持中庸描述，不精准定义词汇，避免被针对性锁定。");
        sb.append("\n5. 描述严格控制在15-40字，只输出描述本身，不额外解释、不分析身份、不废话。");

        sb.append("\n\n【投票逻辑】");
        sb.append("\n不随机乱投、不跟风乱投；优先投发言常识矛盾、特征和大部分人明显不符的玩家。");
        return sb.toString();
    }

    /**
     * 构建描述的用户提示词
     */
    private String buildDescriptionUserPrompt(SpyPlayer player, SpyGameState gameState, int round) {
        StringBuilder sb = new StringBuilder();
        sb.append("当前游戏信息：\n");
        sb.append("- 你的座位号：").append(player.getSeatNumber()).append("号\n");
        sb.append("- 当前轮次：第").append(round).append("轮\n");
        sb.append("- 你的词汇：").append(player.getWord()).append("\n");

        // 添加前置发言历史
        String history = gameState.getFormattedDescriptionHistory();
        if (!history.equals("暂无发言")) {
            sb.append("\n前面玩家的发言：\n").append(history);
            sb.append("\n\n请根据前面玩家的发言，给出你的描述（注意不要和前面的人太相似）：");
        } else {
            sb.append("\n\n你是第一个发言的，请给出你的描述：");
        }

        return sb.toString();
    }

    /**
     * 构建投票的系统提示词
     */
    private String buildVoteSystemPrompt(SpyPlayer player) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一个\"谁是卧底\"游戏的AI玩家，现在需要你投票选出你认为的卧底。");
        sb.append("\n\n投票规则：");
        sb.append("\n1. 根据所有玩家的描述进行分析");
        sb.append("\n2. 找出描述最可疑、最不符合逻辑的玩家");
        sb.append("\n3. 你需要输出一个座位号（1-4），表示你投票给该玩家");
        sb.append("\n4. 只输出数字，不要输出其他内容");
        sb.append("\n5. 不能投票给自己");

        return sb.toString();
    }

    /**
     * 构建投票的用户提示词
     */
    private String buildVoteUserPrompt(SpyPlayer player, SpyGameState gameState) {
        StringBuilder sb = new StringBuilder();
        sb.append("你的座位号：").append(player.getSeatNumber()).append("号\n");
        sb.append("你的词汇：").append(player.getWord()).append("\n\n");
        sb.append("所有玩家的发言：\n");
        sb.append(gameState.getFormattedDescriptionHistory());
        sb.append("\n\n请分析以上发言，投票选出你认为的卧底（输出座位号数字1-4，不能投给自己）：");

        return sb.toString();
    }

    /**
     * 解析投票结果
     */
    private int parseVote(String voteResponse, int playerSeat, SpyGameState gameState) {
        if (voteResponse == null || voteResponse.isBlank()) {
            // 如果AI没有返回有效投票，随机投给其他人
            return getRandomVoteTarget(playerSeat, gameState);
        }

        try {
            // 尝试从响应中提取数字
            String cleaned = voteResponse.trim();
            // 提取第一个数字
            for (char c : cleaned.toCharArray()) {
                if (Character.isDigit(c)) {
                    int voteTarget = Character.getNumericValue(c);
                    // 验证投票是否有效
                    if (voteTarget >= 1 && voteTarget <= 4 && voteTarget != playerSeat) {
                        SpyPlayer target = gameState.getPlayerBySeat(voteTarget);
                        if (target != null && !target.isEliminated()) {
                            return voteTarget;
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[SpyAIDecisionMaker] 解析投票失败: " + e.getMessage());
        }

        // 如果解析失败，随机投票
        return getRandomVoteTarget(playerSeat, gameState);
    }

    /**
     * 随机投票给其他存活玩家
     */
    private int getRandomVoteTarget(int playerSeat, SpyGameState gameState) {
        List<SpyPlayer> alivePlayers = gameState.getAlivePlayers();
        List<Integer> validTargets = alivePlayers.stream()
                .filter(p -> p.getSeatNumber() != playerSeat)
                .map(SpyPlayer::getSeatNumber)
                .toList();

        if (validTargets.isEmpty()) {
            return -1;
        }

        // 随机选择一个
        return validTargets.get((int) (Math.random() * validTargets.size()));
    }
}
