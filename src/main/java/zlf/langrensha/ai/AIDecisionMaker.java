package zlf.langrensha.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import zlf.langrensha.model.*;

import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI 决策器
 * 调用 DeepSeekClient 获取 AI 回复，解析为游戏决策
 */
public class AIDecisionMaker {

    private final DeepSeekClient client;
    private final PromptBuilder promptBuilder;
    private final ObjectMapper objectMapper;
    private final Random random;

    // 用于从AI回复中提取JSON的正则（支持markdown代码块包裹）
    private static final Pattern JSON_PATTERN = Pattern.compile("\\{[^{}]*}");

    public AIDecisionMaker(DeepSeekClient client) {
        this.client = client;
        this.promptBuilder = new PromptBuilder();
        this.objectMapper = new ObjectMapper();
        this.random = new Random();
    }

    // ==================== 决策结果类 ====================

    /**
     * 警徽移交决策结果
     */
    public record SheriffBadgeDecision(String action, int target) {}

    /**
     * 狼人决策：目标 + 理由
     */
    public record WolfDecision(int target, String reason) {}

    /**
     * 奇迹商人决策：目标 + 技能
     */
    public record MerchantDecision(int target, Skill skill) {}

    /**
     * 女巫决策：行动 + 目标
     */
    public record WitchDecision(String action, int target) {}

    // ==================== 各决策方法 ====================

    /**
     * 夜晚行动：返回目标座位号
     */
    public int decideNightTarget(Player player, GameState state, String actionDesc) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildNightActionPrompt(player, state, actionDesc);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("target")) {
                int target = json.get("target").asInt(-1);
                if (isValidAliveTarget(target, state)) {
                    return target;
                }
            }
        }

        // 兜底：随机选择一个存活玩家
        System.out.println("[AIDecisionMaker] 夜晚行动解析失败，随机选择目标");
        return randomAliveTarget(state, player.getSeatNumber());
    }

    /**
     * 白天发言：返回发言文本
     */
    public String decideSpeech(Player player, GameState state) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildSpeechPrompt(player, state);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("speech")) {
                String speech = json.get("speech").asText("");
                if (!speech.isBlank()) {
                    return speech;
                }
            }
        }

        // 兜底发言
        System.out.println("[AIDecisionMaker] 发言解析失败，使用默认发言");
        return "我暂时没有太多信息，先观察一下大家的发言再做判断。";
    }

    /**
     * 投票：返回投票目标座位号
     */
    public int decideVote(Player player, GameState state, List<Integer> candidates) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildVotePrompt(player, state, candidates);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("target")) {
                int target = json.get("target").asInt(-1);
                if (candidates.contains(target)) {
                    return target;
                }
            }
        }

        // 兜底：随机选择候选人
        System.out.println("[AIDecisionMaker] 投票解析失败，随机投票");
        return candidates.get(random.nextInt(candidates.size()));
    }

    /**
     * 是否参选警长
     */
    public boolean decideSheriffRun(Player player, GameState state) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildSheriffCampaignPrompt(player, state, false);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("run")) {
                return json.get("run").asBoolean(false);
            }
        }

        // 兜底：好人50%概率参选，狼人30%概率参选
        System.out.println("[AIDecisionMaker] 参选决策解析失败，随机决定");
        return random.nextDouble() < (player.getRole().isGoodSide() ? 0.5 : 0.3);
    }

    /**
     * 竞选发言
     */
    public String decideSheriffSpeech(Player player, GameState state) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildSheriffCampaignPrompt(player, state, true);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("speech")) {
                String speech = json.get("speech").asText("");
                if (!speech.isBlank()) {
                    return speech;
                }
            }
        }

        System.out.println("[AIDecisionMaker] 竞选发言解析失败，使用默认发言");
        return "我希望能当选警长，带领大家找出狼人，我会公正地使用警徽的权力。";
    }

    /**
     * 警长投票：返回投票目标
     */
    public int decideSheriffVote(Player player, GameState state, List<Integer> candidates) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildSheriffVotePrompt(player, state, candidates);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("target")) {
                int target = json.get("target").asInt(-1);
                if (candidates.contains(target)) {
                    return target;
                }
            }
        }

        System.out.println("[AIDecisionMaker] 警长投票解析失败，随机投票");
        return candidates.get(random.nextInt(candidates.size()));
    }

    /**
     * 遗言
     */
    public String decideLastWords(Player player, GameState state) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildLastWordsPrompt(player, state);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("speech")) {
                String speech = json.get("speech").asText("");
                if (!speech.isBlank()) {
                    return speech;
                }
            }
        }

        System.out.println("[AIDecisionMaker] 遗言解析失败，使用默认遗言");
        return "我没什么好说的了，希望好人能赢。";
    }

    /**
     * 警徽移交决策
     * @param player 警长玩家
     * @param state 游戏状态
     * @param deathReason 死亡原因
     * @return 警徽决策结果：action("transfer"或"destroy") 和 target(目标座位号，如果是destroy则为-1)
     */
    public SheriffBadgeDecision decideSheriffBadgeTransfer(Player player, GameState state, String deathReason) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildSheriffBadgeDecisionPrompt(player, state, deathReason);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("action")) {
                String action = json.get("action").asText("");
                if ("transfer".equals(action) && json.has("target")) {
                    int target = json.get("target").asInt(-1);
                    // 验证目标是存活的玩家
                    if (isValidAliveTarget(target, state) && target != player.getSeatNumber()) {
                        return new SheriffBadgeDecision("transfer", target);
                    }
                } else if ("destroy".equals(action)) {
                    return new SheriffBadgeDecision("destroy", -1);
                }
            }
        }

        // 兜底：70%概率移交，30%概率撕掉
        System.out.println("[AIDecisionMaker] 警徽移交决策解析失败，使用默认决策");
        boolean transfer = random.nextDouble() < 0.7;
        if (transfer) {
            // 随机选择一个存活玩家
            int target = randomAliveTarget(state, player.getSeatNumber());
            return new SheriffBadgeDecision("transfer", target);
        } else {
            return new SheriffBadgeDecision("destroy", -1);
        }
    }

    /**
     * 狼人讨论杀人决策
     */
    public WolfDecision decideWolfKill(Player player, GameState state, List<Player> aliveWolves) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildWolfDiscussPrompt(player, state, aliveWolves);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("target")) {
                int target = json.get("target").asInt(-1);
                String reason = json.has("reason") ? json.get("reason").asText("无") : "无";
                if (isValidAliveTarget(target, state) && !isWolf(target, state)) {
                    return new WolfDecision(target, reason);
                }
            }
        }

        // 兜底：随机选择一个非狼人存活玩家
        System.out.println("[AIDecisionMaker] 狼人决策解析失败，随机选择目标");
        int fallbackTarget = randomNonWolfTarget(state);
        return new WolfDecision(fallbackTarget, "随机选择");
    }

    /**
     * 奇迹商人选择技能
     */
    public MerchantDecision decideMerchantSkill(Player player, GameState state) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildMiracleMerchantPrompt(player, state);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("target") && json.has("skill")) {
                int target = json.get("target").asInt(-1);
                String skillName = json.get("skill").asText("");
                Skill skill = parseSkill(skillName);
                if (skill != null && isValidAliveTarget(target, state) && target != player.getSeatNumber()) {
                    return new MerchantDecision(target, skill);
                }
            }
        }

        // 兜底：随机选择目标和技能
        System.out.println("[AIDecisionMaker] 商人决策解析失败，随机选择");
        int fallbackTarget = randomAliveTarget(state, player.getSeatNumber());
        Skill[] skills = Skill.values();
        Skill fallbackSkill = skills[random.nextInt(skills.length)];
        return new MerchantDecision(fallbackTarget, fallbackSkill);
    }

    /**
     * 守护行动：返回守护目标座位号
     */
    public int decideGuardTarget(Player player, GameState state, int lastProtected) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildGuardPrompt(player, state, lastProtected);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("target")) {
                int target = json.get("target").asInt(-1);
                if (isValidAliveTarget(target, state) && target != lastProtected) {
                    return target;
                }
            }
        }

        // 兜底：随机选择（排除上一晚守护的目标）
        System.out.println("[AIDecisionMaker] 守护决策解析失败，随机选择");
        List<Player> validTargets = state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != lastProtected)
                .toList();
        if (validTargets.isEmpty()) {
            return state.getAlivePlayers().getFirst().getSeatNumber();
        }
        return validTargets.get(random.nextInt(validTargets.size())).getSeatNumber();
    }

    /**
     * 女巫行动决策
     */
    public WitchDecision decideWitchAction(Player player, GameState state,
                                            int killedSeat, boolean hasAntidote, boolean hasPoison) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildWitchActionPrompt(player, state, killedSeat, hasAntidote, hasPoison);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("action")) {
                String action = json.get("action").asText("");
                int target = json.has("target") ? json.get("target").asInt(-1) : -1;

                switch (action) {
                    case "save" -> {
                        if (hasAntidote && killedSeat > 0) {
                            return new WitchDecision("save", killedSeat);
                        }
                    }
                    case "poison" -> {
                        if (hasPoison && isValidAliveTarget(target, state)) {
                            return new WitchDecision("poison", target);
                        }
                    }
                    case "skip" -> {
                        return new WitchDecision("skip", -1);
                    }
                }
            }
        }

        // 兜底：不使用药剂
        System.out.println("[AIDecisionMaker] 女巫决策解析失败，默认跳过");
        return new WitchDecision("skip", -1);
    }

    /**
     * 额外毒药技能决策（由奇迹商人赋予）
     */
    public WitchDecision decideExtraPoison(Player player, GameState state) {
        String systemPrompt = promptBuilder.buildSystemPrompt(player, state);
        String userPrompt = promptBuilder.buildExtraPoisonPrompt(player, state);

        String response = client.chat(systemPrompt, userPrompt);
        if (response != null) {
            JsonNode json = extractJson(response);
            if (json != null && json.has("action")) {
                String action = json.get("action").asText("");
                int target = json.has("target") ? json.get("target").asInt(-1) : -1;

                if ("poison".equals(action) && isValidAliveTarget(target, state)
                        && target != player.getSeatNumber()) {
                    return new WitchDecision("poison", target);
                } else if ("skip".equals(action)) {
                    return new WitchDecision("skip", -1);
                }
            }
        }

        // 兆底：不使用毒药
        System.out.println("[AIDecisionMaker] 额外毒药决策解析失败，默认跳过");
        return new WitchDecision("skip", -1);
    }

    // ==================== JSON 提取与解析工具 ====================

    /**
     * 从AI回复文本中提取JSON对象（支持markdown代码块包裹）
     */
    private JsonNode extractJson(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }

        text=text.replaceAll("“|”","\"");

        try {
            // 先尝试直接解析整个文本
            return objectMapper.readTree(text.trim());
        } catch (Exception ignored) {
            // 直接解析失败，尝试用正则提取
        }

        // 尝试从markdown代码块中提取
        Pattern codeBlockPattern = Pattern.compile("```(?:json)?\\s*\\n?(\\{.*?})\\s*\\n?```", Pattern.DOTALL);
        Matcher codeBlockMatcher = codeBlockPattern.matcher(text);
        if (codeBlockMatcher.find()) {
            try {
                return objectMapper.readTree(codeBlockMatcher.group(1).trim());
            } catch (Exception ignored) {
            }
        }

        // 尝试匹配任意JSON对象
        Matcher jsonMatcher = JSON_PATTERN.matcher(text);
        while (jsonMatcher.find()) {
            try {
                return objectMapper.readTree(jsonMatcher.group().trim());
            } catch (Exception ignored) {
            }
        }

        System.err.println("[AIDecisionMaker] 无法从AI回复中提取JSON: " + text);
        return null;
    }

    /**
     * 解析技能名称
     */
    private Skill parseSkill(String skillName) {
        if (skillName == null || skillName.isBlank()) return null;
        try {
            return Skill.valueOf(skillName.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            System.err.println("[AIDecisionMaker] 无法识别的技能名: " + skillName);
            return null;
        }
    }

    // ==================== 兜底工具方法 ====================

    /**
     * 判断目标座位号是否为有效的存活玩家
     */
    private boolean isValidAliveTarget(int seatNumber, GameState state) {
        return seatNumber > 0 && state.isAlive(seatNumber);
    }

    /**
     * 判断目标是否为狼人
     */
    private boolean isWolf(int seatNumber, GameState state) {
        Player p = state.getPlayerBySeat(seatNumber);
        return p != null && p.getRole().isWolf();
    }

    /**
     * 随机选择一个存活玩家（排除指定座位号）
     */
    private int randomAliveTarget(GameState state, int excludeSeat) {
        List<Player> targets = state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != excludeSeat)
                .toList();
        if (targets.isEmpty()) {
            return state.getAlivePlayers().getFirst().getSeatNumber();
        }
        return targets.get(random.nextInt(targets.size())).getSeatNumber();
    }

    /**
     * 随机选择一个存活的非狼人玩家
     */
    private int randomNonWolfTarget(GameState state) {
        List<Player> goodPlayers = state.getAliveGoodPlayers();
        if (goodPlayers.isEmpty()) {
            return state.getAlivePlayers().getFirst().getSeatNumber();
        }
        return goodPlayers.get(random.nextInt(goodPlayers.size())).getSeatNumber();
    }
}
