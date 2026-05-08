package zlf.langrensha.engine;

import zlf.langrensha.ai.AIDecisionMaker;
import zlf.langrensha.model.GameRecord;
import zlf.langrensha.model.GameState;
import zlf.langrensha.model.Player;
import zlf.langrensha.util.ConsoleUtil;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 警长竞选管理器
 */
public class SheriffElection {

    private final AIDecisionMaker aiDecisionMaker;

    public SheriffElection(AIDecisionMaker aiDecisionMaker) {
        this.aiDecisionMaker = aiDecisionMaker;
    }

    /**
     * 执行警长竞选流程
     */
    public void conductElection(GameState state) {
        ConsoleUtil.printHeader("🛡️ 警长竞选阶段");

        // 1. 每个存活玩家决定是否参选
        List<Player> candidates = new ArrayList<>();
        for (Player player : state.getAlivePlayersBySeat()) {
            boolean wantToRun;
            if (player.isHuman()) {
                wantToRun = ConsoleUtil.readYesNo("你是否要参选警长？");
            } else {
                wantToRun = aiDecisionMaker.decideSheriffRun(player, state);
                ConsoleUtil.printInfo(player.getSeatNumber() + "号玩家" + (wantToRun ? "参选" : "不参选"));
            }
            if (wantToRun) {
                candidates.add(player);
            }
        }

        // 2. 处理特殊情况
        if (candidates.isEmpty()) {
            ConsoleUtil.printInfo("无人参选，本局无警长。");
            state.setSheriffElected(true);
            state.setSheriffSeat(-1);
            return;
        }
        if (candidates.size() == 1) {
            Player winner = candidates.get(0);
            ConsoleUtil.printInfo(winner.getSeatNumber() + "号玩家是唯一参选者，直接当选警长！");
            setAsSheriff(state, winner);
            return;
        }

        ConsoleUtil.printInfo("参选者: " + candidates.stream()
                .map(p -> p.getSeatNumber() + "号")
                .collect(Collectors.joining("、")));

        // 3. 参选者发表竞选发言
        ConsoleUtil.printDivider();
        ConsoleUtil.printInfo("竞选发言阶段");
        for (Player candidate : candidates) {
            String speech;
            if (candidate.isHuman()) {
                speech = ConsoleUtil.readStringInput("请发表你的竞选发言: ");
            } else {
                speech = aiDecisionMaker.decideSheriffSpeech(candidate, state);
            }
            ConsoleUtil.printSpeech(candidate.getSeatNumber(), speech);
            state.addRecord(new GameRecord(GameRecord.RecordType.SHERIFF_CAMPAIGN,
                    candidate.getSeatNumber(), speech, state.getDayNumber(), true));
        }

        // 4. 非参选存活玩家投票
        List<Integer> candidateSeats = candidates.stream()
                .map(Player::getSeatNumber).collect(Collectors.toList());
        Map<Integer, Double> voteResult = conductSheriffVote(state, candidateSeats, null);

        // 5. 处理投票结果
        List<Integer> topCandidates = getTopVoted(voteResult);
        if (topCandidates.size() == 1) {
            Player winner = state.getPlayerBySeat(topCandidates.get(0));
            ConsoleUtil.printInfo(winner.getSeatNumber() + "号玩家当选警长！");
            setAsSheriff(state, winner);
        } else {
            // 平票PK
            ConsoleUtil.printInfo("平票！" + topCandidates.stream().map(s -> s + "号")
                    .collect(Collectors.joining("、")) + "进入PK发言");

            for (int seat : topCandidates) {
                Player p = state.getPlayerBySeat(seat);
                String speech;
                if (p.isHuman()) {
                    speech = ConsoleUtil.readStringInput("请发表PK发言: ");
                } else {
                    speech = aiDecisionMaker.decideSheriffSpeech(p, state);
                }
                ConsoleUtil.printSpeech(p.getSeatNumber(), speech);
                state.addRecord(new GameRecord(GameRecord.RecordType.SHERIFF_CAMPAIGN,
                        p.getSeatNumber(), "[PK] " + speech, state.getDayNumber(), true));
            }

            // PK后再投票
            Map<Integer, Double> pkVoteResult = conductSheriffVote(state, topCandidates, null);
            List<Integer> pkTopCandidates = getTopVoted(pkVoteResult);

            if (pkTopCandidates.size() == 1) {
                Player winner = state.getPlayerBySeat(pkTopCandidates.get(0));
                ConsoleUtil.printInfo(winner.getSeatNumber() + "号玩家当选警长！");
                setAsSheriff(state, winner);
            } else {
                ConsoleUtil.printInfo("再次平票，警徽流失，本局无警长。");
                state.setSheriffElected(true);
                state.setSheriffSeat(-1);
            }
        }
    }

    /**
     * 执行警长投票（非参选者投票）
     */
    private Map<Integer, Double> conductSheriffVote(GameState state, List<Integer> candidateSeats,
                                                     List<Integer> excludeSeats) {
        ConsoleUtil.printDivider();
        ConsoleUtil.printInfo("警长投票阶段");

        Map<Integer, Double> voteCount = new HashMap<>();
        for (int seat : candidateSeats) {
            voteCount.put(seat, 0.0);
        }

        for (Player voter : state.getAlivePlayersBySeat()) {
            // 参选者不参与警长投票
            if (candidateSeats.contains(voter.getSeatNumber())) {
                continue; // 参选者不投票
            }

            int target;
            if (voter.isHuman()) {
                target = ConsoleUtil.readSeatChoice("请选择你支持的警长候选人: ", candidateSeats);
            } else {
                target = aiDecisionMaker.decideSheriffVote(voter, state, candidateSeats);
            }

            double weight = voter.isSheriff() ? 1.5 : 1.0;
            voteCount.merge(target, weight, Double::sum);
            ConsoleUtil.printVote(voter.getSeatNumber(), target);

            state.addRecord(new GameRecord(GameRecord.RecordType.SHERIFF_VOTE,
                    voter.getSeatNumber(), "投票给" + target + "号", state.getDayNumber(), true));
        }

        // 打印投票统计
        ConsoleUtil.printDivider();
        ConsoleUtil.printInfo("投票统计:");
        for (var entry : voteCount.entrySet()) {
            ConsoleUtil.printInfo(entry.getKey() + "号: " + entry.getValue() + "票");
        }

        return voteCount;
    }

    /**
     * 获取最高票的座位号列表
     */
    private List<Integer> getTopVoted(Map<Integer, Double> voteCount) {
        double maxVotes = voteCount.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        return voteCount.entrySet().stream()
                .filter(e -> e.getValue() == maxVotes)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /**
     * 设置玩家为警长
     */
    private void setAsSheriff(GameState state, Player player) {
        player.setSheriff(true);
        state.setSheriffSeat(player.getSeatNumber());
        state.setSheriffElected(true);
        state.addRecord(new GameRecord(GameRecord.RecordType.SYSTEM, player.getSeatNumber(),
                player.getSeatNumber() + "号玩家当选警长", state.getDayNumber(), true));
    }
}
