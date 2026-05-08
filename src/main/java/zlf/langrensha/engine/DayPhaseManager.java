package zlf.langrensha.engine;

import zlf.langrensha.ai.AIDecisionMaker;
import zlf.langrensha.model.*;
import zlf.langrensha.util.ConsoleUtil;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 白天阶段管理器
 */
public class DayPhaseManager {

    private final AIDecisionMaker aiDecisionMaker;
    private final SheriffElection sheriffElection;
    private final VictoryChecker victoryChecker;
    private final NightPhaseManager nightPhaseManager;
    private final Random random = new Random();

    /**
     * 白天结果
     */
    public record DayResult(List<Integer> exiledSeats, boolean wolfExploded) {}

    public DayPhaseManager(AIDecisionMaker aiDecisionMaker, SheriffElection sheriffElection,
                           VictoryChecker victoryChecker, NightPhaseManager nightPhaseManager) {
        this.aiDecisionMaker = aiDecisionMaker;
        this.sheriffElection = sheriffElection;
        this.victoryChecker = victoryChecker;
        this.nightPhaseManager = nightPhaseManager;
    }

    /**
     * 处理完整白天流程
     */
    public DayResult processDay(GameState state, List<Integer> nightDeadSeats, NightPhaseManager.NightResult nightResult) {
        ConsoleUtil.printHeader("☀️ 第" + state.getDayNumber() + "天 白天");

        List<Integer> allExiled = new ArrayList<>();

        // 第一天：先进行警长竞选，再宣布死讯
        if (state.getDayNumber() == 1 && !state.isSheriffElected()) {
            // a) 警长竞选（此时死亡信息尚未应用，AI不知道谁死了）
            sheriffElection.conductElection(state);
            
            // b) 警长竞选结束后，应用夜晚死亡结果
            if (nightResult != null) {
                nightPhaseManager.applyNightDeaths(state, nightResult);
            }
            
            // c) 检查警长是否在夜晚死亡，如果是则处理警徽移交
            handleNightSheriffDeath(state, nightDeadSeats);
            
            // d) 奇迹商人推断交易结果
            if (state.isMerchantUsedSkill()) {
                resolveMerchantTradeResult(state, nightDeadSeats);
            }
            
            // e) 宣布死讯
            announceDeaths(state, nightDeadSeats);
        } else {
            // 非第一天：先应用死亡结果，再宣布死讯
            // a) 应用夜晚死亡结果
            if (nightResult != null) {
                nightPhaseManager.applyNightDeaths(state, nightResult);
            }
            
            // b) 检查警长是否在夜晚死亡，如果是则处理警徽移交
            handleNightSheriffDeath(state, nightDeadSeats);
            
            // c) 宣布死讯
            announceDeaths(state, nightDeadSeats);
        }

        // e) 检查胜负
        VictoryChecker.CheckResult checkResult = victoryChecker.checkVictory(state);
        if (checkResult.gameOver()) {
            return new DayResult(allExiled, false);
        }

        // f) 发言阶段
        boolean wolfExploded = speechPhase(state);
        if (wolfExploded) {
            return new DayResult(allExiled, true);
        }

        // g) 投票放逐阶段
        int exiledSeat = votePhase(state);
        if (exiledSeat > 0) {
            allExiled.add(exiledSeat);
        }

        return new DayResult(allExiled, false);
    }

    // ==================== 宣布死讯 ====================

    /**
     * 处理警长夜晚死亡时的警徽移交
     * 在应用夜晚死亡结果后调用，检查警长是否死亡并处理警徽移交
     */
    private void handleNightSheriffDeath(GameState state, List<Integer> nightDeadSeats) {
        if (nightDeadSeats == null || nightDeadSeats.isEmpty()) {
            return;
        }
        
        // 检查警长是否在夜晚死亡的玩家列表中
        Player sheriff = state.getSheriff();
        if (sheriff != null && nightDeadSeats.contains(sheriff.getSeatNumber())) {
            // 警长在夜晚死亡，处理警徽移交
            handleSheriffDeath(state, sheriff);
        }
    }

    /**
     * 奇迹商人推断交易结果（警长竞选结束后）
     */
    private void resolveMerchantTradeResult(GameState state, List<Integer> nightDeadSeats) {
        // 查找奇迹商人（可能已死亡）
        Player miracleMerchant = state.getPlayers().stream()
                .filter(p -> p.getRole() == Role.MIRACLE_MERCHANT)
                .findFirst()
                .orElse(null);
        
        if (miracleMerchant == null) return;
        
        // 如果奇迹商人还活着，说明交易成功
        if (miracleMerchant.isAlive()) {
            // 交易成功，现在才告知商人
            if (miracleMerchant.isHuman()) {
                ConsoleUtil.printDay("【奇迹商人提示】你发现自己还活着，说明昨晚的交易成功了！");
            }
            miracleMerchant.addKnownInfo("天亮后你还活着，说明交易成功（对方是好人）");
        } else {
            // 商人死亡，但无法确定是交易失败还是被刀
            // 商人已死，不需要额外提示
        }
    }

    private void announceDeaths(GameState state, List<Integer> nightDeadSeats) {
        if (nightDeadSeats == null || nightDeadSeats.isEmpty()) {
            ConsoleUtil.printDay("昨晚是平安夜，无人出局。");
            return;
        }

        ConsoleUtil.printDay("昨晚出局的玩家：");
        for (int seat : nightDeadSeats) {
            ConsoleUtil.printDeath(seat, "夜晚死亡");
        }

        // 死亡玩家发遗言（只有第一晚死亡的人才有遗言）
        if (state.getDayNumber() == 1) {
            for (int seat : nightDeadSeats) {
                Player deadPlayer = state.getPlayerBySeat(seat);
                if (deadPlayer == null) continue;

                ConsoleUtil.printInfo(seat + "号玩家发表遗言：");
                String lastWords;
                if (deadPlayer.isHuman()) {
                    lastWords = ConsoleUtil.readStringInput("请发表你的遗言: ");
                } else {
                    lastWords = aiDecisionMaker.decideLastWords(deadPlayer, state);
                }
                ConsoleUtil.printSpeech(seat, lastWords);
                state.addRecord(new GameRecord(GameRecord.RecordType.LAST_WORDS, seat,
                        lastWords, state.getDayNumber(), true));
            }
        }
    }

    // ==================== 发言阶段 ====================

    private boolean speechPhase(GameState state) {
        ConsoleUtil.printHeader("💬 发言阶段");

        // 确定发言顺序
        List<Player> speakOrder = determineSpeakOrder(state);

        for (Player player : speakOrder) {
            if (!player.isAlive()) continue;

            String speech;
            if (player.isHuman()) {
                speech = ConsoleUtil.readStringInput("轮到你发言，请输入: ");
            } else {
                speech = aiDecisionMaker.decideSpeech(player, state);
            }

            ConsoleUtil.printSpeech(player.getSeatNumber(), speech);
            state.addRecord(new GameRecord(GameRecord.RecordType.SPEECH, player.getSeatNumber(),
                    speech, state.getDayNumber(), true));

            // 检查狼人自爆（AI极低概率，此处简化：不主动触发AI自爆）
            // 人类狼人可以选择自爆
            if (player.isHuman() && player.getRole().isWolf() && player.getRole() != Role.WOLF_KING) {
                // 不主动提示自爆，简化处理
            }
        }

        return false; // 无人自爆
    }

    /**
     * 确定发言顺序
     */
    private List<Player> determineSpeakOrder(GameState state) {
        List<Player> alivePlayers = state.getAlivePlayersBySeat();
        if (alivePlayers.isEmpty()) return alivePlayers;

        Player sheriff = state.getSheriff();
        int startSeat;

        if (sheriff != null && sheriff.isAlive()) {
            // 有警长：AI警长随机选方向，人类警长选择方向
            boolean fromLeft;
            if (sheriff.isHuman()) {
                int choice = ConsoleUtil.readChoice("警长决定发言顺序:", List.of("从左边（上家）开始", "从右边（下家）开始"));
                fromLeft = (choice == 0);
            } else {
                fromLeft = random.nextBoolean();
            }

            int sheriffIdx = -1;
            for (int i = 0; i < alivePlayers.size(); i++) {
                if (alivePlayers.get(i).getSeatNumber() == sheriff.getSeatNumber()) {
                    sheriffIdx = i;
                    break;
                }
            }

            List<Player> ordered = new ArrayList<>();
            int size = alivePlayers.size();
            if (fromLeft) {
                // 从警长下一个开始顺时针
                for (int i = 1; i < size; i++) {
                    ordered.add(alivePlayers.get((sheriffIdx + i) % size));
                }
            } else {
                // 从警长上一个开始逆时针
                for (int i = 1; i < size; i++) {
                    ordered.add(alivePlayers.get((sheriffIdx - i + size) % size));
                }
            }
            ordered.add(sheriff); // 警长最后发言
            return ordered;
        } else {
            // 无警长：随机一个开始顺时针
            int startIdx = random.nextInt(alivePlayers.size());
            List<Player> ordered = new ArrayList<>();
            for (int i = 0; i < alivePlayers.size(); i++) {
                ordered.add(alivePlayers.get((startIdx + i) % alivePlayers.size()));
            }
            return ordered;
        }
    }

    // ==================== 投票放逐阶段 ====================

    private int votePhase(GameState state) {
        ConsoleUtil.printHeader("🗳️ 投票放逐阶段");

        List<Player> alivePlayers = state.getAlivePlayersBySeat();
        List<Integer> candidates = alivePlayers.stream()
                .map(Player::getSeatNumber).collect(Collectors.toList());

        Map<Integer, Double> voteResult = conductVote(state, candidates);
        List<Integer> topVoted = getTopVoted(voteResult);

        if (topVoted.size() == 1) {
            int exiledSeat = topVoted.get(0);
            return handleExile(state, exiledSeat);
        } else {
            // 平票PK
            ConsoleUtil.printInfo("平票！" + topVoted.stream().map(s -> s + "号")
                    .collect(Collectors.joining("、")) + "进入PK发言");

            for (int seat : topVoted) {
                Player p = state.getPlayerBySeat(seat);
                String speech;
                if (p.isHuman()) {
                    speech = ConsoleUtil.readStringInput("请发表PK发言: ");
                } else {
                    speech = aiDecisionMaker.decideSpeech(p, state);
                }
                ConsoleUtil.printSpeech(seat, speech);
                state.addRecord(new GameRecord(GameRecord.RecordType.SPEECH, seat,
                        "[PK] " + speech, state.getDayNumber(), true));
            }

            // 再次投票（只能投平票者）
            Map<Integer, Double> pkVoteResult = conductVote(state, topVoted);
            List<Integer> pkTopVoted = getTopVoted(pkVoteResult);

            if (pkTopVoted.size() == 1) {
                return handleExile(state, pkTopVoted.get(0));
            } else {
                ConsoleUtil.printInfo("再次平票，本轮无人出局。");
                return -1;
            }
        }
    }

    /**
     * 执行投票
     */
    private Map<Integer, Double> conductVote(GameState state, List<Integer> candidates) {
        Map<Integer, Double> voteCount = new HashMap<>();
        for (int seat : candidates) {
            voteCount.put(seat, 0.0);
        }

        for (Player voter : state.getAlivePlayersBySeat()) {
            int target;
            if (voter.isHuman()) {
                // 人类不能投自己（可选）
                List<Integer> votableCandidates = candidates.stream()
                        .filter(s -> s != voter.getSeatNumber())
                        .collect(Collectors.toList());
                target = ConsoleUtil.readSeatChoice("请选择投票目标: ", votableCandidates);
            } else {
                target = aiDecisionMaker.decideVote(voter, state, candidates);
            }

            double weight = voter.isSheriff() ? 1.5 : 1.0;
            voteCount.merge(target, weight, Double::sum);
            ConsoleUtil.printVote(voter.getSeatNumber(), target);

            state.addRecord(new GameRecord(GameRecord.RecordType.VOTE, voter.getSeatNumber(),
                    "投票给" + target + "号", state.getDayNumber(), true));
        }

        // 打印投票统计
        ConsoleUtil.printDivider();
        ConsoleUtil.printInfo("投票统计:");
        voteCount.entrySet().stream()
                .sorted(Map.Entry.<Integer, Double>comparingByValue().reversed())
                .forEach(e -> ConsoleUtil.printInfo(e.getKey() + "号: " + e.getValue() + "票"));

        return voteCount;
    }

    /**
     * 处理放逐
     */
    private int handleExile(GameState state, int exiledSeat) {
        Player exiled = state.getPlayerBySeat(exiledSeat);
        ConsoleUtil.printDay(exiledSeat + "号玩家被投票放逐！");

        exiled.setAlive(false);
        state.addRecord(new GameRecord(GameRecord.RecordType.DEATH, exiledSeat,
                exiledSeat + "号被投票放逐", state.getDayNumber(), true));

        // 发遗言
        ConsoleUtil.printInfo(exiledSeat + "号玩家发表遗言：");
        String lastWords;
        if (exiled.isHuman()) {
            lastWords = ConsoleUtil.readStringInput("请发表你的遗言: ");
        } else {
            lastWords = aiDecisionMaker.decideLastWords(exiled, state);
        }
        ConsoleUtil.printSpeech(exiledSeat, lastWords);
        state.addRecord(new GameRecord(GameRecord.RecordType.LAST_WORDS, exiledSeat,
                lastWords, state.getDayNumber(), true));

        // 狼王被放逐：可以带走一人
        if (exiled.getRole() == Role.WOLF_KING) {
            int shotTarget = handleWolfKingShot(state, exiled);
            if (shotTarget > 0) {
                // 如果被狼王带走的是警长，处理警徽移交
                Player shotPlayer = state.getPlayerBySeat(shotTarget);
                if (shotPlayer != null && shotPlayer.isSheriff()) {
                    handleSheriffDeath(state, shotPlayer);
                }
                return exiledSeat; // 狼王开枪的人也已标记死亡
            }
        }

        // 如果是警长被放逐，处理警徽移交
        if (exiled.isSheriff()) {
            handleSheriffDeath(state, exiled);
        }

        return exiledSeat;
    }

    /**
     * 狼王开枪
     */
    private int handleWolfKingShot(GameState state, Player wolfKing) {
        ConsoleUtil.printDay("⚡ 狼王发动技能 —— 可以带走一名玩家！");

        List<Integer> validTargets = state.getAlivePlayers().stream()
                .map(Player::getSeatNumber).collect(Collectors.toList());

        if (validTargets.isEmpty()) return -1;

        int target;
        if (wolfKing.isHuman()) {
            target = ConsoleUtil.readSeatChoice("选择带走的目标: ", validTargets);
        } else {
            target = aiDecisionMaker.decideNightTarget(wolfKing, state, "你是狼王，被投票出局，请选择带走一名玩家");
            // 确保目标有效
            if (!validTargets.contains(target)) {
                target = validTargets.get(random.nextInt(validTargets.size()));
            }
        }

        Player shotPlayer = state.getPlayerBySeat(target);
        shotPlayer.setAlive(false);
        ConsoleUtil.printDeath(target, "被狼王带走");
        state.addRecord(new GameRecord(GameRecord.RecordType.DEATH, target,
                target + "号被狼王带走", state.getDayNumber(), true));

        // 被带走的人如果是警长，处理警徽移交
        if (shotPlayer.isSheriff()) {
            handleSheriffDeath(state, shotPlayer);
        }

        return target;
    }

    /**
     * 处理警长死亡时的警徽移交
     * 警长可以选择移交警徽给其他玩家或者撕掉警徽
     */
    private void handleSheriffDeath(GameState state, Player sheriff) {
        ConsoleUtil.printDivider();
        ConsoleUtil.printInfo("【警徽处理】" + sheriff.getSeatNumber() + "号警长出局，需要处理警徽");
        
        // 获取可以移交警徽的目标（存活的玩家）
        List<Player> alivePlayers = state.getAlivePlayers().stream()
                .filter(p -> p.getSeatNumber() != sheriff.getSeatNumber())
                .collect(Collectors.toList());
        
        if (alivePlayers.isEmpty()) {
            // 没有其他存活玩家，警徽流失
            sheriff.setSheriff(false);
            state.setSheriffSeat(-1);
            ConsoleUtil.printInfo("没有可移交警徽的目标，警徽流失。");
            return;
        }
        
        if (sheriff.isHuman()) {
            // 人类警长选择
            List<String> options = new ArrayList<>();
            options.add("移交警徽给其他玩家");
            options.add("撕掉警徽（警徽流失）");
            
            int choice = ConsoleUtil.readChoice("请选择警徽处理方式:", options);
            
            if (choice == 0) {
                // 移交警徽
                List<Integer> validTargets = alivePlayers.stream()
                        .map(Player::getSeatNumber)
                        .collect(Collectors.toList());
                int target = ConsoleUtil.readSeatChoice("选择移交警徽的目标: ", validTargets);
                
                Player newSheriff = state.getPlayerBySeat(target);
                sheriff.setSheriff(false);
                newSheriff.setSheriff(true);
                state.setSheriffSeat(target);
                ConsoleUtil.printInfo(sheriff.getSeatNumber() + "号将警徽移交给了" + target + "号。");
                state.addRecord(new GameRecord(GameRecord.RecordType.SYSTEM, target,
                        target + "号继任警长（" + sheriff.getSeatNumber() + "号移交）", 
                        state.getDayNumber(), true));
            } else {
                // 撕掉警徽
                sheriff.setSheriff(false);
                state.setSheriffSeat(-1);
                ConsoleUtil.printInfo(sheriff.getSeatNumber() + "号撕掉了警徽，警徽流失。");
                state.addRecord(new GameRecord(GameRecord.RecordType.SYSTEM, sheriff.getSeatNumber(),
                        sheriff.getSeatNumber() + "号撕掉了警徽，警徽流失", 
                        state.getDayNumber(), true));
            }
        } else {
            // AI警长决策 - 使用大模型
            AIDecisionMaker.SheriffBadgeDecision decision = aiDecisionMaker.decideSheriffBadgeTransfer(
                    sheriff, state, "夜晚死亡");
            
            if ("transfer".equals(decision.action()) && decision.target() > 0) {
                // 移交警徽
                Player newSheriff = state.getPlayerBySeat(decision.target());
                sheriff.setSheriff(false);
                newSheriff.setSheriff(true);
                state.setSheriffSeat(decision.target());
                ConsoleUtil.printInfo(sheriff.getSeatNumber() + "号将警徽移交给了" + decision.target() + "号。");
                state.addRecord(new GameRecord(GameRecord.RecordType.SYSTEM, decision.target(),
                        decision.target() + "号继任警长（" + sheriff.getSeatNumber() + "号移交）", 
                        state.getDayNumber(), true));
            } else {
                // 撕掉警徽
                sheriff.setSheriff(false);
                state.setSheriffSeat(-1);
                ConsoleUtil.printInfo(sheriff.getSeatNumber() + "号撕掉了警徽，警徽流失。");
                state.addRecord(new GameRecord(GameRecord.RecordType.SYSTEM, sheriff.getSeatNumber(),
                        sheriff.getSeatNumber() + "号撕掉了警徽，警徽流失", 
                        state.getDayNumber(), true));
            }
        }
    }

    /**
     * 获取最高票座位号列表
     */
    private List<Integer> getTopVoted(Map<Integer, Double> voteCount) {
        double maxVotes = voteCount.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        if (maxVotes == 0) return new ArrayList<>();
        return voteCount.entrySet().stream()
                .filter(e -> e.getValue() == maxVotes)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }
}
