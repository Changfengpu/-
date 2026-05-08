package zlf.langrensha.ai;

import zlf.langrensha.model.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 提示词构建器
 * 根据游戏状态和角色视角构建上下文丰富的提示词，是AI行为质量的关键
 */
public class PromptBuilder {

    // ==================== 系统提示词 ====================

    /**
     * 构建系统提示词，告知AI角色身份、游戏规则和行为要求
     */
    public String buildSystemPrompt(Player player, GameState state) {
        StringBuilder sb = new StringBuilder();
        sb.append("你正在参加一局狼人杀游戏，这是10人奇迹商人板。\n");
        sb.append("板子配置：3狼人（含1狼王）+ 1预言家 + 1女巫 + 1奇迹商人 + 4平民。\n\n");

        sb.append("【你的身份】\n");
        sb.append("你是").append(player.getSeatNumber()).append("号玩家，角色是【")
                .append(player.getRole().getDisplayName()).append("】。\n");
        if (player.isSheriff()) {
            sb.append("你当前是警长，拥有1.5票的投票权。\n");
        }

        // 角色目标和技能说明
        sb.append("\n【角色说明】\n");
        switch (player.getRole()) {
            case WEREWOLF -> {
                sb.append("你是狼人，目标是消灭所有好人。\n");
                sb.append("你的技能：每晚可以和狼人队友讨论，选择一名玩家进行袭击。\n");
                appendWolfTeamInfo(sb, player, state);
            }
            case WOLF_KING -> {
                sb.append("你是狼王，属于狼人阵营，目标是消灭所有好人。\n");
                sb.append("你的技能：每晚可以和狼人队友讨论袭击目标。被投票出局时可以开枪带走一名玩家（被毒死不能开枪）。\n");
                appendWolfTeamInfo(sb, player, state);
            }
            case SEER -> {
                sb.append("你是预言家，属于好人阵营，目标是找出并消灭所有狼人。\n");
                sb.append("你的技能：每晚可以查验一名玩家，得知其是好人还是狼人。\n");
            }
            case WITCH -> {
                sb.append("你是女巫，属于好人阵营，目标是帮助好人获胜。\n");
                sb.append("你的技能：拥有一瓶解药（可以救人）和一瓶毒药（可以毒杀），整局各限一次。\n");
                sb.append("解药状态：").append(state.isWitchHasAntidote() ? "有" : "已使用").append("\n");
                sb.append("毒药状态：").append(state.isWitchHasPoison() ? "有" : "已使用").append("\n");
            }
            case MIRACLE_MERCHANT -> {
                sb.append("你是奇迹商人，属于好人阵营，目标是帮助好人获胜。\n");
                sb.append("你的技能：首夜可以将一个特殊技能赋予其他玩家（查验/毒药/守护，三选一）。\n");
                sb.append("赋予后，你仍然是奇迹商人（神职角色）。\n");
            }
            case VILLAGER -> {
                sb.append("你是平民，属于好人阵营，目标是通过投票和发言帮助好人找出狼人。\n");
                sb.append("你没有特殊技能，但你的逻辑分析和投票非常重要。\n");
            }
        }

        // 额外技能说明
        if (player.hasExtraSkill()) {
            sb.append("\n【额外技能】\n");
            sb.append("奇迹商人赋予了你【").append(player.getExtraSkill().getDisplayName()).append("】：");
            sb.append(player.getExtraSkill().getDescription()).append("\n");
            if (player.isExtraSkillUsed()) {
                sb.append("（该技能已使用）\n");
            } else {
                sb.append("（该技能尚未使用）\n");
            }
        }

        // 基本游戏规则
        sb.append("\n【游戏规则摘要】\n");
        sb.append("- 游戏分为夜晚和白天两个阶段循环进行\n");
        sb.append("- 夜晚：狼人选择袭击目标，特殊身份依次行动\n");
        sb.append("- 白天：公布昨晚死讯，存活玩家依次发言，然后投票放逐\n");
        sb.append("- 首日会进行警长竞选，警长票数为1.5票，出局后可移交警徽\n");
        sb.append("- 狼人全部出局或好人阵营被屠城（平民全死或神职全死）则游戏结束\n");
        sb.append("- 被投票放逐的玩家可以发表遗言\n");

        // 行为要求
        sb.append("\n【行为要求】\n");
        sb.append("- 你必须像一个真实的狼人杀玩家一样思考和发言\n");
        sb.append("- 不要暴露自己是AI，要表现得自然、有情感\n");
        sb.append("- 发言要有逻辑，引用具体的场上信息作为依据\n");
        sb.append("- 严格按照要求的JSON格式返回，不要有多余内容\n");

        return sb.toString();
    }

    /**
     * 附加狼人队友信息
     */
    private void appendWolfTeamInfo(StringBuilder sb, Player player, GameState state) {
        sb.append("你的狼人队友：");
        List<Player> wolves = state.getAliveWolves();
        for (Player wolf : wolves) {
            if (wolf.getSeatNumber() != player.getSeatNumber()) {
                sb.append(wolf.getSeatNumber()).append("号（")
                        .append(wolf.getRole().getDisplayName()).append("）、");
            }
        }
        // 也列出已出局的队友
        List<Player> deadWolves = state.getPlayers().stream()
                .filter(p -> p.getRole().isWolf() && !p.isAlive() && p.getSeatNumber() != player.getSeatNumber())
                .toList();
        if (!deadWolves.isEmpty()) {
            sb.append("\n已出局的队友：");
            for (Player wolf : deadWolves) {
                sb.append(wolf.getSeatNumber()).append("号、");
            }
        }
        sb.append("\n");
    }

    // ==================== 警徽移交提示词 ====================

    /**
     * 构建警徽移交决策提示词
     * @param player 警长玩家
     * @param state 游戏状态
     * @param deathReason 死亡原因
     * @return 提示词
     */
    public String buildSheriffBadgeDecisionPrompt(Player player, GameState state, String deathReason) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        sb.append("你当前是警长，由于").append(deathReason).append("，你即将出局。\n");
        sb.append("作为警长，你需要决定如何处理警徽。\n\n");

        sb.append("【警徽处理选项】\n");
        sb.append("1. 移交警徽：选择一名存活玩家继承警长身份\n");
        sb.append("   - 警长拥有1.5票投票权\n");
        sb.append("   - 可以组织发言顺序\n");
        sb.append("   - 出局后可以继续移交警徽\n");
        sb.append("2. 撕掉警徽：警徽流失，本局不再有警长\n\n");

        sb.append("【决策建议】\n");
        if (player.getRole().isGoodSide()) {
            sb.append("你是好人阵营的警长，应该：\n");
            sb.append("- 优先移交警徽给你信任的好人玩家\n");
            sb.append("- 考虑将警徽交给预言家、女巫等神职角色\n");
            sb.append("- 根据场上发言和投票行为判断玩家身份\n");
            sb.append("- 如果认为场上狼人优势，可以考虑撕掉警徽\n");
        } else {
            sb.append("你是狼人阵营的警长（伪装），应该：\n");
            sb.append("- 考虑将警徽交给狼人队友（如果你知道谁是队友）\n");
            sb.append("- 或者交给容易被你操控的好人玩家\n");
            sb.append("- 如果移交警徽会暴露你的狼人身份，可以考虑撕掉警徽\n");
            sb.append("- 权衡利弊后做出最有利的选择\n");
        }

        sb.append("\n【存活玩家列表】\n");
        List<Player> alivePlayers = state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != player.getSeatNumber())
                .toList();
        for (Player p : alivePlayers) {
            sb.append(p.getSeatNumber()).append("号\n");
        }

        sb.append("\n请根据你的身份、场上发言记录和已知信息，做出最合理的决策。\n");
        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"action\": \"transfer\" 或 \"destroy\", \"target\": 座位号（如果action是transfer）}\n");
        sb.append("示例1（移交）：{\"action\": \"transfer\", \"target\": 3}\n");
        sb.append("示例2（撕掉）：{\"action\": \"destroy\"}\n");

        return sb.toString();
    }

    // ==================== 各场景 User Prompt ====================

    /**
     * 夜晚角色行动提示词
     */
    public String buildNightActionPrompt(Player player, GameState state, String actionDescription) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        sb.append("现在是夜晚，你需要执行行动。\n");
        sb.append(actionDescription).append("\n\n");

        // 列出可选目标
        sb.append("存活玩家座位号：");
        sb.append(state.getAlivePlayers().stream()
                .map(p -> String.valueOf(p.getSeatNumber()))
                .collect(Collectors.joining(", ")));
        sb.append("\n\n");

        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"target\": 座位号}\n");

        return sb.toString();
    }

    /**
     * 白天发言提示词
     */
    public String buildSpeechPrompt(Player player, GameState state) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        sb.append("现在是白天发言阶段，轮到你发言了。\n\n");

        // 根据阵营引导发言策略
        if (player.getRole().isGoodSide()) {
            sb.append("【发言策略提示】\n");
            sb.append("- 你是好人阵营，需要通过逻辑分析找出狼人\n");
            sb.append("- 分析场上各玩家的发言逻辑，找出矛盾和破绽\n");
            sb.append("- 可以分享你的推理过程，引导其他好人一起投票\n");
            sb.append("- 如果你有查验信息，考虑是否公开（注意时机）\n");
        } else {
            sb.append("【发言策略提示】\n");
            sb.append("- 你是狼人阵营，需要伪装成好人\n");
            sb.append("- 发言要有逻辑，不要露出马脚\n");
            sb.append("- 可以尝试引导投票方向，把怀疑转移到好人身上\n");
            sb.append("- 如果有队友被怀疑，可以适当帮忙洗白（但不要太明显）\n");
            sb.append("- 也可以选择踩一个不重要的队友来取信于好人\n");
        }

        sb.append("\n要求：发言内容要自然，像真人说话，控制在100-200字之间。\n");
        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"speech\": \"你的发言内容\"}\n");

        return sb.toString();
    }

    /**
     * 投票提示词
     */
    public String buildVotePrompt(Player player, GameState state, List<Integer> candidates) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        sb.append("现在是投票阶段，你需要选择一名玩家投票放逐。\n\n");

        sb.append("可投票的候选人座位号：");
        sb.append(candidates.stream().map(String::valueOf).collect(Collectors.joining(", ")));
        sb.append("\n\n");

        // 列出本轮发言记录
        sb.append("【本轮发言回顾】\n");
        List<GameRecord> todaySpeeches = state.getRecordsByDay(state.getDayNumber()).stream()
                .filter(r -> r.getType() == GameRecord.RecordType.SPEECH)
                .toList();
        if (todaySpeeches.isEmpty()) {
            sb.append("暂无发言记录\n");
        } else {
            for (GameRecord record : todaySpeeches) {
                sb.append(record.getPlayerSeat()).append("号: ").append(record.getContent()).append("\n");
            }
        }

        sb.append("\n请根据发言内容和你掌握的信息，选择你认为最可疑的玩家投票。\n");
        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"target\": 座位号}\n");

        return sb.toString();
    }

    /**
     * 警长竞选提示词
     */
    public String buildSheriffCampaignPrompt(Player player, GameState state, boolean wantToRun) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        if (!wantToRun) {
            sb.append("现在是警长竞选阶段，你需要决定是否参与竞选。\n");
            sb.append("警长拥有1.5票的投票权，且出局后可以将警徽移交给信任的玩家。\n\n");
            sb.append("请根据你的身份和当前局势，决定是否参选。\n");
            sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
            sb.append("{\"run\": true或false}\n");
        } else {
            sb.append("你已经决定参与警长竞选，现在需要给出竞选发言。\n");
            sb.append("竞选发言要展示你的逻辑能力和领导力，争取其他玩家的支持。\n\n");
            sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
            sb.append("{\"speech\": \"你的竞选发言内容\"}\n");
        }

        return sb.toString();
    }

    /**
     * 警长投票提示词
     */
    public String buildSheriffVotePrompt(Player player, GameState state, List<Integer> candidates) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        sb.append("现在是警长投票阶段，你需要从竞选者中选出一位作为警长。\n\n");

        sb.append("竞选者座位号：");
        sb.append(candidates.stream().map(String::valueOf).collect(Collectors.joining(", ")));
        sb.append("\n\n");

        // 列出竞选发言
        sb.append("【竞选发言回顾】\n");
        List<GameRecord> campaignSpeeches = state.getRecords().stream()
                .filter(r -> r.getType() == GameRecord.RecordType.SHERIFF_CAMPAIGN)
                .toList();
        if (campaignSpeeches.isEmpty()) {
            sb.append("暂无竞选发言记录\n");
        } else {
            for (GameRecord record : campaignSpeeches) {
                sb.append(record.getPlayerSeat()).append("号: ").append(record.getContent()).append("\n");
            }
        }

        sb.append("\n请选择你认为最适合当警长的玩家投票。\n");
        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"target\": 座位号}\n");

        return sb.toString();
    }

    /**
     * 遗言提示词
     */
    public String buildLastWordsPrompt(Player player, GameState state) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        sb.append("你已经被投票出局了，现在可以发表遗言。\n");
        sb.append("遗言是你最后的发言机会，");

        if (player.getRole().isGoodSide()) {
            sb.append("你可以揭示你知道的信息，帮助好人阵营。\n");
        } else {
            sb.append("你可以继续误导好人，或者留下扰乱视听的信息。\n");
        }

        sb.append("\n请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"speech\": \"你的遗言内容\"}\n");

        return sb.toString();
    }

    /**
     * 狼人夜晚讨论提示词
     */
    public String buildWolfDiscussPrompt(Player player, GameState state, List<Player> aliveWolves) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【狼人队友信息】\n");
        for (Player wolf : aliveWolves) {
            sb.append(wolf.getSeatNumber()).append("号 - ").append(wolf.getRole().getDisplayName());
            if (wolf.getSeatNumber() == player.getSeatNumber()) {
                sb.append("（你自己）");
            }
            sb.append("\n");
        }

        sb.append("\n【当前任务】\n");
        sb.append("现在是夜晚，狼人讨论阶段。你需要和队友商量今晚刀谁。\n");
        sb.append("请考虑以下因素：\n");
        sb.append("- 谁对狼人阵营威胁最大（如预言家、有信息量的好人）\n");
        sb.append("- 谁被刀后不容易暴露你们的身份\n");
        sb.append("- 是否需要考虑守卫和女巫的干扰\n\n");

        sb.append("存活的非狼人玩家座位号：");
        sb.append(state.getAlivePlayers().stream()
                .filter(p -> !p.getRole().isWolf())
                .map(p -> String.valueOf(p.getSeatNumber()))
                .collect(Collectors.joining(", ")));
        sb.append("\n\n");

        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"target\": 座位号, \"reason\": \"选择这个目标的理由\"}\n");

        return sb.toString();
    }

    /**
     * 奇迹商人首夜选择技能提示词
     */
    public String buildMiracleMerchantPrompt(Player player, GameState state) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));

        sb.append("\n【当前任务】\n");
        sb.append("你是奇迹商人，现在是首夜，你需要选择将一个特殊技能赋予其他玩家。\n\n");

        sb.append("可选技能：\n");
        sb.append("1. SEER_CHECK（查验技能）- 被赋予者可以在夜晚查验一名玩家的身份\n");
        sb.append("2. WITCH_POISON（毒药技能）- 被赋予者可以在夜晚毒杀一名玩家\n");
        sb.append("3. GUARD_PROTECT（守护技能）- 被赋予者可以在夜晚守护一名玩家免受狼人袭击\n\n");

        sb.append("你可以选择任意一名其他存活玩家赋予技能（不能给自己）。\n");
        sb.append("赋予后你仍然是奇迹商人（神职角色）。\n\n");

        sb.append("可选目标座位号：");
        sb.append(state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != player.getSeatNumber())
                .map(p -> String.valueOf(p.getSeatNumber()))
                .collect(Collectors.joining(", ")));
        sb.append("\n\n");

        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"target\": 座位号, \"skill\": \"SEER_CHECK\"或\"WITCH_POISON\"或\"GUARD_PROTECT\"}\n");

        return sb.toString();
    }

    /**
     * 守护行动提示词
     */
    public String buildGuardPrompt(Player player, GameState state, int lastProtected) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        sb.append("你拥有守护技能，现在需要选择今晚守护的目标。\n");
        sb.append("被守护的玩家今晚不会被狼人袭击致死。\n");
        if (lastProtected > 0) {
            sb.append("注意：你昨晚守护了").append(lastProtected).append("号玩家，不能连续两晚守同一个人！\n");
        }
        sb.append("\n");

        sb.append("可守护的存活玩家座位号：");
        sb.append(state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != lastProtected)
                .map(p -> String.valueOf(p.getSeatNumber()))
                .collect(Collectors.joining(", ")));
        sb.append("\n\n");

        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"target\": 座位号}\n");

        return sb.toString();
    }

    // ==================== 女巫专用提示词（含在夜晚行动中）====================

    /**
     * 构建女巫行动的 User Prompt（含被刀信息和药剂状态）
     */
    public String buildWitchActionPrompt(Player player, GameState state, int killedSeat,
                                          boolean hasAntidote, boolean hasPoison) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        sb.append("你是女巫，现在是夜晚，你需要决定是否使用药剂。\n\n");

        if (killedSeat > 0) {
            sb.append("【今晚情报】今晚").append(killedSeat).append("号玩家被狼人袭击了。\n");
        } else {
            sb.append("【今晚情报】今晚没有人被狼人袭击（可能被守卫保护了）。\n");
        }

        sb.append("解药状态：").append(hasAntidote ? "可用" : "已使用").append("\n");
        sb.append("毒药状态：").append(hasPoison ? "可用" : "已使用").append("\n\n");

        sb.append("你可以选择以下操作之一：\n");
        if (hasAntidote && killedSeat > 0) {
            sb.append("1. 使用解药救").append(killedSeat).append("号 → {\"action\": \"save\", \"target\": ")
                    .append(killedSeat).append("}\n");
        }
        if (hasPoison) {
            sb.append("2. 使用毒药毒杀某人 → {\"action\": \"poison\", \"target\": 座位号}\n");
            sb.append("   可毒杀的目标：");
            sb.append(state.getAlivePlayers().stream()
                    .filter(p -> p.getSeatNumber() != player.getSeatNumber())
                    .map(p -> String.valueOf(p.getSeatNumber()))
                    .collect(Collectors.joining(", ")));
            sb.append("\n");
        }
        sb.append("3. 不使用任何药剂 → {\"action\": \"skip\", \"target\": -1}\n\n");

        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"action\": \"save\"或\"poison\"或\"skip\", \"target\": 座位号}\n");

        return sb.toString();
    }

    // ==================== 额外毒药专用提示词 ====================

    /**
     * 构建额外毒药技能（由奇迹商人赋予）的 AI 提示词
     */
    public String buildExtraPoisonPrompt(Player player, GameState state) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildGameSituationSummary(state));
        sb.append(buildRecordsSummary(state));
        sb.append(buildPrivateInfoSummary(player));

        sb.append("\n【当前任务】\n");
        sb.append("你的原始角色是【").append(player.getRole().getDisplayName()).append("】，");
        sb.append("你额外被奇迹商人赋予了一次性的毒药技能。\n");
        sb.append("现在是夜晚，你需要决定是否使用这瓶毒药毒杀一名其他玩家。\n");
        sb.append("注意：毒药只能使用一次，用后就没有了。\n\n");

        sb.append("可毒杀的目标座位号：");
        sb.append(state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != player.getSeatNumber())
                .map(p -> String.valueOf(p.getSeatNumber()))
                .collect(Collectors.joining(", ")));
        sb.append("\n\n");

        sb.append("你可以选择以下操作之一：\n");
        sb.append("1. 使用毒药毒杀某人 → {\"action\": \"poison\", \"target\": 座位号}\n");
        sb.append("2. 不使用毒药 → {\"action\": \"skip\", \"target\": -1}\n\n");

        sb.append("请严格按照以下JSON格式回复（不要有任何多余内容）：\n");
        sb.append("{\"action\": \"poison\"或\"skip\", \"target\": 座位号}\n");

        return sb.toString();
    }

    // ==================== 辅助方法 ====================

    /**
     * 构建当前游戏局势摘要
     */
    public String buildGameSituationSummary(GameState state) {
        StringBuilder sb = new StringBuilder();
        sb.append("【当前局势】\n");
        sb.append("第").append(state.getDayNumber()).append("天");
        sb.append(state.isNight() ? "（夜晚）" : "（白天）").append("\n");

        // 存活玩家
        List<Player> alivePlayers = state.getAlivePlayersBySeat();
        sb.append("存活玩家（共").append(alivePlayers.size()).append("人）：");
        sb.append(alivePlayers.stream()
                .map(p -> {
                    String desc = p.getSeatNumber() + "号";
                    if (p.isSheriff()) desc += "(警长)";
                    return desc;
                })
                .collect(Collectors.joining("、")));
        sb.append("\n");

        // 已出局玩家
        List<Player> deadPlayers = state.getPlayers().stream()
                .filter(p -> !p.isAlive())
                .toList();
        if (!deadPlayers.isEmpty()) {
            sb.append("已出局玩家：");
            sb.append(deadPlayers.stream()
                    .map(p -> p.getSeatNumber() + "号")
                    .collect(Collectors.joining("、")));
            sb.append("\n");
        }

        // 警长信息
        if (state.isSheriffElected()) {
            if (state.getSheriffSeat() > 0) {
                sb.append("当前警长：").append(state.getSheriffSeat()).append("号\n");
            } else {
                sb.append("警长已出局，无人继承\n");
            }
        } else if (state.getDayNumber() == 1 && !state.isNight()) {
            sb.append("警长尚未选出\n");
        }

        return sb.toString();
    }

    /**
     * 构建历史公开记录摘要
     */
    public String buildRecordsSummary(GameState state) {
        List<GameRecord> publicRecords = state.getPublicRecords();
        if (publicRecords.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("\n【历史公开记录】\n");

        int currentDay = -1;
        for (GameRecord record : publicRecords) {
            if (record.getDayNumber() != currentDay) {
                currentDay = record.getDayNumber();
                sb.append("--- 第").append(currentDay).append("天 ---\n");
            }
            sb.append("[").append(record.getType().getDisplayName()).append("] ");
            if (record.getPlayerSeat() > 0) {
                sb.append(record.getPlayerSeat()).append("号: ");
            }
            sb.append(record.getContent()).append("\n");
        }

        return sb.toString();
    }

    /**
     * 构建该角色的私密已知信息摘要
     */
    public String buildPrivateInfoSummary(Player player) {
        List<String> knownInfo = player.getKnownInfo();
        if (knownInfo == null || knownInfo.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("\n【你的私密信息（只有你知道）】\n");
        for (String info : knownInfo) {
            sb.append("- ").append(info).append("\n");
        }

        return sb.toString();
    }
}
