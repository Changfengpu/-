package zlf.langrensha.engine;

import zlf.langrensha.ai.AIDecisionMaker;
import zlf.langrensha.model.*;
import zlf.langrensha.util.ConsoleUtil;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 夜晚阶段管理器
 */
public class NightPhaseManager {

    private final AIDecisionMaker aiDecisionMaker;
    private final Set<NightResult> appliedResults = new HashSet<>();

    /**
     * 夜晚结果
     */
    public record NightResult(List<Integer> deadSeats, Map<Integer, String> deathReasons) {}

    public NightPhaseManager(AIDecisionMaker aiDecisionMaker) {
        this.aiDecisionMaker = aiDecisionMaker;
    }

    /**
     * 处理完整夜晚流程
     */
    public NightResult processNight(GameState state) {
        Player humanPlayer = state.getHumanPlayer();
        ConsoleUtil.printHeader("🌙 第" + state.getDayNumber() + "天 夜晚");

        if (humanPlayer != null && !humanPlayer.getRole().isWolf()
                && humanPlayer.getRole() != Role.SEER
                && humanPlayer.getRole() != Role.WITCH
                && !(humanPlayer.getRole() == Role.MIRACLE_MERCHANT && !state.isMerchantUsedSkill())
                && !hasActiveExtraSkill(humanPlayer, state)) {
            ConsoleUtil.printNight("夜晚降临，请闭眼...");
        }

        // 记录夜晚各种行动结果
        int wolfKillTarget = -1;
        int guardTarget = -1;
        int witchSaveTarget = -1;
        int witchPoisonTarget = -1;
        int extraPoisonTarget = -1;
        boolean merchantTradeFailed = false;

        // a) 奇迹商人行动（仅首夜）
        if (state.getDayNumber() == 1 && !state.isMerchantUsedSkill()) {
            merchantTradeFailed = processMerchantAction(state, humanPlayer);
        }

        // b) 守护行动
        guardTarget = processGuardAction(state, humanPlayer);

        // c) 狼人行动
        wolfKillTarget = processWolfAction(state, humanPlayer);

        // d) 预言家行动
        processSeerAction(state, humanPlayer);

        // e) 幸运儿查验（如有）
        processExtraSeerAction(state, humanPlayer);

        // f) 女巫行动
        int[] witchResult = processWitchAction(state, humanPlayer, wolfKillTarget, guardTarget);
        witchSaveTarget = witchResult[0];
        witchPoisonTarget = witchResult[1];

        // g) 幸运儿毒药（如有）
        extraPoisonTarget = processExtraPoisonAction(state, humanPlayer);

        // h) 夜晚结算
        return resolveNight(state, wolfKillTarget, guardTarget, witchSaveTarget,
                witchPoisonTarget, extraPoisonTarget, merchantTradeFailed);
    }

    // ==================== 奇迹商人 ====================

    private boolean processMerchantAction(GameState state, Player humanPlayer) {
        Player merchant = state.getAlivePlayerByRole(Role.MIRACLE_MERCHANT);
        if (merchant == null || !merchant.isAlive()) return false;

        boolean isHumanMerchant = merchant.isHuman();
        if (isHumanMerchant) {
            ConsoleUtil.printNight("奇迹商人请睁眼 —— 选择赋予技能的目标和技能类型");
        }

        int target;
        Skill skill;

        if (isHumanMerchant) {
            List<Integer> validTargets = state.getAlivePlayers().stream()
                    .filter(p -> p.getSeatNumber() != merchant.getSeatNumber())
                    .map(Player::getSeatNumber).collect(Collectors.toList());
            target = ConsoleUtil.readSeatChoice("选择赋予技能的目标玩家: ", validTargets);

            List<String> skillOptions = List.of(
                    "查验技能（每晚查验一人身份）",
                    "毒药技能（可毒杀一名玩家，一次性）",
                    "守护技能（每晚守护一人免受狼人袭击）"
            );
            int choice = ConsoleUtil.readChoice("选择赋予的技能:", skillOptions);
            switch (choice) {
                case 0:
                    skill = Skill.SEER_CHECK;
                    break;
                case 1:
                    skill = Skill.WITCH_POISON;
                    break;
                case 2:
                default:
                    skill = Skill.GUARD_PROTECT;
                    break;
            }
        } else {
            AIDecisionMaker.MerchantDecision decision = aiDecisionMaker.decideMerchantSkill(merchant, state);
            target = decision.target();
            skill = decision.skill();
        }

        // 处理结果
        Player targetPlayer = state.getPlayerBySeat(target);
        state.setMerchantUsedSkill(true);
        state.setMerchantTarget(target);
        state.setMerchantGivenSkill(skill);

        if (targetPlayer.getRole().isWolf()) {
            // 交易失败：目标是狼人（但不立即告知商人）
            merchant.addKnownInfo("首夜将" + skill.getDisplayName() + "交给了" + target + "号");
            return true; // 商人将死亡
        } else {
            // 交易成功（但不立即告知商人）
            targetPlayer.setExtraSkill(skill);
            merchant.addKnownInfo("首夜将" + skill.getDisplayName() + "赋予了" + target + "号");

            // 通知被赋予技能的玩家
            if (targetPlayer.isHuman()) {
                ConsoleUtil.printNight("你被奇迹商人赋予了【" + skill.getDisplayName() + "】！" + skill.getDescription());
            }
            targetPlayer.addKnownInfo("被奇迹商人赋予了" + skill.getDisplayName());
            return false;
        }
    }

    // ==================== 守护行动 ====================

    private int processGuardAction(GameState state, Player humanPlayer) {
        // 找到拥有守护技能的存活玩家
        Player guard = state.getAlivePlayerWithExtraSkill(Skill.GUARD_PROTECT);
        if (guard == null) return -1;

        int lastProtected = state.getGuardLastProtected();
        boolean isHumanGuard = guard.isHuman();

        if (isHumanGuard) {
            ConsoleUtil.printNight("守护技能激活 —— 选择今晚守护的目标");
            if (lastProtected > 0) {
                ConsoleUtil.printNight("注意：不能连续两晚守护同一人（上次守护了" + lastProtected + "号）");
            }
        }

        List<Integer> validTargets = state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != lastProtected)
                .map(Player::getSeatNumber).collect(Collectors.toList());

        int target;
        if (isHumanGuard) {
            target = ConsoleUtil.readSeatChoice("选择守护目标: ", validTargets);
            ConsoleUtil.printNight("你守护了" + target + "号玩家。");
        } else {
            target = aiDecisionMaker.decideGuardTarget(guard, state, lastProtected);
        }

        state.setGuardLastProtected(target);
        guard.addKnownInfo("第" + state.getDayNumber() + "夜守护了" + target + "号");
        return target;
    }

    // ==================== 狼人行动 ====================

    private int processWolfAction(GameState state, Player humanPlayer) {
        List<Player> aliveWolves = state.getAliveWolves();
        if (aliveWolves.isEmpty()) return -1;

        boolean humanIsWolf = humanPlayer != null && humanPlayer.isAlive() && humanPlayer.getRole().isWolf();

        if (humanIsWolf) {
            ConsoleUtil.printNight("狼人请睁眼 —— 与队友协商刀杀目标");
            ConsoleUtil.printInfo("你的狼人队友: " + aliveWolves.stream()
                    .filter(w -> w.getSeatNumber() != humanPlayer.getSeatNumber())
                    .map(w -> w.getSeatNumber() + "号(" + w.getRole().getDisplayName() + ")")
                    .collect(Collectors.joining("、")));
        }

        // 收集每个狼人的选择
        Map<Integer, Integer> wolfChoices = new LinkedHashMap<>(); // seat -> target
        Player wolfKing = null;

        for (Player wolf : aliveWolves) {
            if (wolf.getRole() == Role.WOLF_KING) wolfKing = wolf;

            int target;
            if (wolf.isHuman()) {
                List<Integer> validTargets = state.getAlivePlayers().stream()
                        .filter(p -> !p.getRole().isWolf())
                        .map(Player::getSeatNumber).collect(Collectors.toList());
                target = ConsoleUtil.readSeatChoice("选择今晚刀杀的目标: ", validTargets);
            } else {
                AIDecisionMaker.WolfDecision decision = aiDecisionMaker.decideWolfKill(wolf, state, aliveWolves);
                target = decision.target();
                if (humanIsWolf) {
                    ConsoleUtil.printNight(wolf.getSeatNumber() + "号选择刀" + target + "号 (" + decision.reason() + ")");
                }
            }
            wolfChoices.put(wolf.getSeatNumber(), target);
        }

        // 取多数意见决定最终目标
        int finalTarget = resolveWolfTarget(wolfChoices, wolfKing);

        if (humanIsWolf) {
            ConsoleUtil.printNight("最终决定: 刀杀" + finalTarget + "号玩家");
        }

        // 狼人队友知道刀了谁
        for (Player wolf : aliveWolves) {
            wolf.addKnownInfo("第" + state.getDayNumber() + "夜刀了" + finalTarget + "号");
        }

        return finalTarget;
    }

    /**
     * 狼人投票取多数：相同票数取狼王意见
     */
    private int resolveWolfTarget(Map<Integer, Integer> wolfChoices, Player wolfKing) {
        // 统计各目标被选次数
        Map<Integer, Integer> targetCount = new HashMap<>();
        for (int target : wolfChoices.values()) {
            targetCount.merge(target, 1, Integer::sum);
        }

        int maxCount = targetCount.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<Integer> topTargets = targetCount.entrySet().stream()
                .filter(e -> e.getValue() == maxCount)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        if (topTargets.size() == 1) {
            return topTargets.get(0);
        }

        // 平票时以狼王为准
        if (wolfKing != null && wolfChoices.containsKey(wolfKing.getSeatNumber())) {
            return wolfChoices.get(wolfKing.getSeatNumber());
        }

        // 没有狼王就取第一个
        return topTargets.get(0);
    }

    // ==================== 预言家行动 ====================

    private void processSeerAction(GameState state, Player humanPlayer) {
        Player seer = state.getAlivePlayerByRole(Role.SEER);
        if (seer == null) return;

        boolean isHumanSeer = seer.isHuman();
        if (isHumanSeer) {
            ConsoleUtil.printNight("预言家请睁眼 —— 选择今晚查验的目标");
        }

        List<Integer> validTargets = state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != seer.getSeatNumber())
                .map(Player::getSeatNumber).collect(Collectors.toList());

        int target;
        if (isHumanSeer) {
            target = ConsoleUtil.readSeatChoice("选择查验目标: ", validTargets);
        } else {
            target = aiDecisionMaker.decideNightTarget(seer, state, "选择一名玩家查验其身份（好人/狼人）");
        }

        Player targetPlayer = state.getPlayerBySeat(target);
        String result = targetPlayer.getRole().isWolf() ? "狼人" : "好人";

        if (isHumanSeer) {
            ConsoleUtil.printNight("查验结果: " + target + "号玩家是【" + result + "】");
        }
        seer.addKnownInfo("第" + state.getDayNumber() + "夜查验" + target + "号，结果是" + result);
    }

    // ==================== 幸运儿查验 ====================

    private void processExtraSeerAction(GameState state, Player humanPlayer) {
        Player extraSeer = state.getAlivePlayerWithExtraSkill(Skill.SEER_CHECK);
        if (extraSeer == null || extraSeer.isExtraSkillUsed()) return;
        // 不要和真正的预言家重复（如果预言家获得了查验技能，其实相当于多一次查验）
        // 但按规则，奇迹商人不会给自己，所以这里直接处理

        boolean isHuman = extraSeer.isHuman();
        if (isHuman) {
            ConsoleUtil.printNight("你的查验技能激活 —— 选择查验目标");
        }

        List<Integer> validTargets = state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != extraSeer.getSeatNumber())
                .map(Player::getSeatNumber).collect(Collectors.toList());

        int target;
        if (isHuman) {
            target = ConsoleUtil.readSeatChoice("选择查验目标: ", validTargets);
        } else {
            target = aiDecisionMaker.decideNightTarget(extraSeer, state, "使用查验技能，选择一名玩家查验其身份");
        }

        Player targetPlayer = state.getPlayerBySeat(target);
        String result = targetPlayer.getRole().isWolf() ? "狼人" : "好人";

        if (isHuman) {
            ConsoleUtil.printNight("查验结果: " + target + "号玩家是【" + result + "】");
        }
        extraSeer.addKnownInfo("第" + state.getDayNumber() + "夜（额外查验）" + target + "号，结果是" + result);
        extraSeer.setExtraSkillUsed(true);
    }

    // ==================== 女巫行动 ====================

    private int[] processWitchAction(GameState state, Player humanPlayer, int wolfKillTarget, int guardTarget) {
        Player witch = state.getAlivePlayerByRole(Role.WITCH);
        if (witch == null) return new int[]{-1, -1};

        boolean isHumanWitch = witch.isHuman();
        boolean hasAntidote = state.isWitchHasAntidote();
        boolean hasPoison = state.isWitchHasPoison();

        if (!hasAntidote && !hasPoison) return new int[]{-1, -1};

        // 计算女巫看到的被刀者：如果被守护了，女巫看到的还是被刀的那个人
        int killedSeatForWitch = wolfKillTarget;

        if (isHumanWitch) {
            ConsoleUtil.printNight("女巫请睁眼");
            if (hasAntidote && killedSeatForWitch > 0) {
                ConsoleUtil.printNight("今晚" + killedSeatForWitch + "号玩家被狼人袭击了。");
            } else if (!hasAntidote) {
                ConsoleUtil.printNight("你已没有解药。");
            }
        }

        // 首夜女巫可以自救
        boolean canSelfSave = (state.getDayNumber() == 1) && hasAntidote
                && killedSeatForWitch == witch.getSeatNumber();

        int saveTarget = -1;
        int poisonTarget = -1;

        // 判断是否被刀的是自己且不是首夜（不允许自救）
        boolean isSelfTargeted = killedSeatForWitch == witch.getSeatNumber();
        boolean cannotSelfSave = isSelfTargeted && state.getDayNumber() > 1;

        if (isHumanWitch) {
            // 解药选择
            if (hasAntidote && killedSeatForWitch > 0) {
                if (cannotSelfSave) {
                    ConsoleUtil.printNight("规则：女巫只能首夜自救，本夜不可自救。");
                } else {
                    boolean useSave = ConsoleUtil.readYesNo("是否使用解药救" + killedSeatForWitch + "号？");
                    if (useSave) {
                        saveTarget = killedSeatForWitch;
                        state.setWitchHasAntidote(false);
                        ConsoleUtil.printNight("你使用了解药救了" + killedSeatForWitch + "号。");
                    }
                }
            }

            // 毒药选择（解药和毒药不能同一晚使用）
            if (saveTarget == -1 && hasPoison) {
                boolean usePoison = ConsoleUtil.readYesNo("是否使用毒药？");
                if (usePoison) {
                    List<Integer> validTargets = state.getAlivePlayers().stream()
                            .filter(p -> p.getSeatNumber() != witch.getSeatNumber())
                            .map(Player::getSeatNumber).collect(Collectors.toList());
                    poisonTarget = ConsoleUtil.readSeatChoice("选择毒杀目标: ", validTargets);
                    state.setWitchHasPoison(false);
                    ConsoleUtil.printNight("你使用了毒药毒杀" + poisonTarget + "号。");
                }
            }
        } else {
            // AI女巫：如果被刀的是自己且不是首夜，不允许自救（hasAntidote视为false）
            boolean aiEffectiveAntidote = cannotSelfSave ? false : hasAntidote;
            AIDecisionMaker.WitchDecision decision = aiDecisionMaker.decideWitchAction(
                    witch, state, killedSeatForWitch, aiEffectiveAntidote, hasPoison);

            switch (decision.action()) {
                case "save":
                    saveTarget = decision.target();
                    state.setWitchHasAntidote(false);
                    break;
                case "poison":
                    poisonTarget = decision.target();
                    state.setWitchHasPoison(false);
                    break;
            }
        }

        // 记录女巫信息
        if (saveTarget > 0) {
            witch.addKnownInfo("第" + state.getDayNumber() + "夜用解药救了" + saveTarget + "号");
        }
        if (poisonTarget > 0) {
            witch.addKnownInfo("第" + state.getDayNumber() + "夜用毒药毒了" + poisonTarget + "号");
        }
        // 只有当女巫有解药时，才能知道谁被刀了（用完解药后不再感知刀人信息）
        if (killedSeatForWitch > 0 && hasAntidote) {
            witch.addKnownInfo("第" + state.getDayNumber() + "夜" + killedSeatForWitch + "号被狼人袭击");
        }

        return new int[]{saveTarget, poisonTarget};
    }

    // ==================== 幸运儿毒药 ====================

    private int processExtraPoisonAction(GameState state, Player humanPlayer) {
        Player extraPoison = state.getAlivePlayerWithExtraSkill(Skill.WITCH_POISON);
        if (extraPoison == null || extraPoison.isExtraSkillUsed()) return -1;

        boolean isHuman = extraPoison.isHuman();
        if (isHuman) {
            ConsoleUtil.printNight("你的毒药技能激活 —— 是否使用？");
            boolean usePoison = ConsoleUtil.readYesNo("是否使用毒药技能？");
            if (!usePoison) return -1;

            List<Integer> validTargets = state.getAlivePlayers().stream()
                    .filter(p -> p.getSeatNumber() != extraPoison.getSeatNumber())
                    .map(Player::getSeatNumber).collect(Collectors.toList());
            int target = ConsoleUtil.readSeatChoice("选择毒杀目标: ", validTargets);
            extraPoison.setExtraSkillUsed(true);
            ConsoleUtil.printNight("你使用了毒药毒杀" + target + "号。");
            extraPoison.addKnownInfo("第" + state.getDayNumber() + "夜使用额外毒药毒了" + target + "号");
            return target;
        } else {
            // AI决策是否使用毒药 - 使用额外毒药专用提示词
            AIDecisionMaker.WitchDecision decision = aiDecisionMaker.decideExtraPoison(
                    extraPoison, state);
            if ("poison".equals(decision.action()) && decision.target() > 0) {
                extraPoison.setExtraSkillUsed(true);
                extraPoison.addKnownInfo("第" + state.getDayNumber() + "夜使用额外毒药毒了" + decision.target() + "号");
                return decision.target();
            }
            return -1;
        }
    }

    // ==================== 夜晚结算 ====================

    private NightResult resolveNight(GameState state, int wolfKillTarget, int guardTarget,
                                     int witchSaveTarget, int witchPoisonTarget,
                                     int extraPoisonTarget, boolean merchantTradeFailed) {
        List<Integer> deadSeats = new ArrayList<>();
        Map<Integer, String> deathReasons = new HashMap<>();

        // 处理狼刀目标
        if (wolfKillTarget > 0) {
            boolean saved = false;
            boolean guarded = (wolfKillTarget == guardTarget);
            boolean witchSaved = (wolfKillTarget == witchSaveTarget);

            if (guarded && witchSaved) {
                // 同守同救 = 死亡
                deadSeats.add(wolfKillTarget);
                deathReasons.put(wolfKillTarget, "夜晚死亡");
            } else if (guarded || witchSaved) {
                // 只被守护或只被救 = 存活
                saved = true;
            } else {
                // 无保护 = 死亡
                deadSeats.add(wolfKillTarget);
                deathReasons.put(wolfKillTarget, "夜晚死亡");
            }
        }

        // 处理女巫毒药（守护无法挡毒药）
        if (witchPoisonTarget > 0 && !deadSeats.contains(witchPoisonTarget)) {
            deadSeats.add(witchPoisonTarget);
            deathReasons.put(witchPoisonTarget, "夜晚死亡");
        }

        // 处理幸运儿毒药
        if (extraPoisonTarget > 0 && !deadSeats.contains(extraPoisonTarget)) {
            deadSeats.add(extraPoisonTarget);
            deathReasons.put(extraPoisonTarget, "夜晚死亡");
        }

        // 处理商人交易失败
        if (merchantTradeFailed) {
            Player merchant = state.getAlivePlayerByRole(Role.MIRACLE_MERCHANT);
            if (merchant != null && !deadSeats.contains(merchant.getSeatNumber())) {
                deadSeats.add(merchant.getSeatNumber());
                deathReasons.put(merchant.getSeatNumber(), "夜晚死亡");
            }
        }

        // 注意：不再在这里更新玩家存活状态和添加记录
        // 这些操作将在警长竞选后由 applyNightDeaths 方法执行

        return new NightResult(deadSeats, deathReasons);
    }
    
    /**
     * 应用夜晚死亡结果（更新玩家状态和添加记录）
     * 这个方法应该在警长竞选结束后调用
     */
    public void applyNightDeaths(GameState state, NightResult nightResult) {
        if (appliedResults.contains(nightResult)) {
            return; // 已经应用过了
        }
        appliedResults.add(nightResult);
        
        for (int seat : nightResult.deadSeats()) {
            Player p = state.getPlayerBySeat(seat);
            if (p != null) {
                p.setAlive(false);
                state.addRecord(new GameRecord(GameRecord.RecordType.DEATH, seat,
                        seat + "号玩家夜晚出局", state.getDayNumber(), true));
            }
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 检查玩家是否有活跃的额外技能需要在夜晚使用
     */
    private boolean hasActiveExtraSkill(Player player, GameState state) {
        if (player == null || !player.hasExtraSkill()) return false;
        Skill skill = player.getExtraSkill();
        return switch (skill) {
            case GUARD_PROTECT -> true; // 每晚可用
            case SEER_CHECK -> !player.isExtraSkillUsed(); // 一次性
            case WITCH_POISON -> !player.isExtraSkillUsed(); // 一次性
        };
    }
}
