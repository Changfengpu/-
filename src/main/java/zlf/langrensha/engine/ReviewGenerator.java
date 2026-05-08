package zlf.langrensha.engine;

import zlf.langrensha.model.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 游戏复盘生成器
 */
public class ReviewGenerator {

    private GameState state;

    public ReviewGenerator(GameState state) {
        this.state = state;
    }

    /**
     * 生成并打印完整复盘
     */
    public void printReview() {
        System.out.println();
        System.out.println("════════════════════════════════════════════════════════════");
        System.out.println("  📋 游戏复盘 📋");
        System.out.println("════════════════════════════════════════════════════════════");
        System.out.println();

        // 打印角色配置
        printRoleConfiguration();

        // 按天数打印复盘
        int totalDays = state.getDayNumber();
        for (int day = 1; day <= totalDays; day++) {
            printDayReview(day);
        }

        System.out.println();
        System.out.println("════════════════════════════════════════════════════════════");
    }

    /**
     * 打印角色配置
     */
    private void printRoleConfiguration() {
        System.out.println("【角色配置】");
        for (Player player : state.getPlayers()) {
            String humanMark = player.isHuman() ? " [你]" : "";
            System.out.printf("  %d号 - %s%s%n", 
                    player.getSeatNumber(), 
                    player.getRole().getDisplayName(),
                    humanMark);
        }
        System.out.println();
    }

    /**
     * 打印某一天的复盘
     */
    private void printDayReview(int day) {
        System.out.println("第" + day + "天");
        System.out.println();

        // 夜晚阶段
        printNightReview(day);

        // 白天阶段
        printDayPhaseReview(day);

        System.out.println();
    }

    /**
     * 打印夜晚阶段复盘
     */
    private void printNightReview(int day) {
        System.out.println("  （夜晚）");

        // 获取该天夜晚的相关记录
        List<GameRecord> nightRecords = state.getRecords().stream()
                .filter(r -> r.getDayNumber() == day)
                .collect(Collectors.toList());

        // 从玩家已知信息中提取夜晚行动
        printMerchantAction(day);
        printGuardAction(day);
        printWolfAction(day);
        printSeerAction(day);
        printExtraSeerAction(day);
        printWitchAction(day);
        printExtraPoisonAction(day);
        printNightDeaths(day);
    }

    /**
     * 打印奇迹商人行动
     */
    private void printMerchantAction(int day) {
        if (day != 1 || !state.isMerchantUsedSkill()) return;

        Player merchant = state.getPlayers().stream()
                .filter(p -> p.getRole() == Role.MIRACLE_MERCHANT)
                .findFirst()
                .orElse(null);

        if (merchant != null) {
            int target = state.getMerchantTarget();
            Skill skill = state.getMerchantGivenSkill();
            Player targetPlayer = state.getPlayerBySeat(target);

            if (targetPlayer != null && skill != null) {
                String result = targetPlayer.getRole().isWolf() ? "（交易失败，目标是狼人）" : "（交易成功）";
                System.out.printf("  %d号（奇迹商人） 赋予技能 %s 给 %d号（%s）%s%n",
                        merchant.getSeatNumber(),
                        skill.getDisplayName(),
                        target,
                        targetPlayer.getRole().getDisplayName(),
                        result);
            }
        }
    }

    /**
     * 打印守护行动
     */
    private void printGuardAction(int day) {
        // 查找拥有守护技能的玩家
        Player guard = state.getPlayers().stream()
                .filter(p -> p.hasExtraSkill(Skill.GUARD_PROTECT))
                .findFirst()
                .orElse(null);

        // 如果没有额外守护技能，查找守卫（如果有的话）
        if (guard == null) {
            guard = state.getPlayers().stream()
                    .filter(p -> p.getRole().getDisplayName().equals("守卫"))
                    .findFirst()
                    .orElse(null);
        }

        if (guard != null) {
            // 从已知信息中查找守护记录
            String guardInfo = guard.getKnownInfo().stream()
                    .filter(info -> info.contains("第" + day + "夜守护"))
                    .findFirst()
                    .orElse(null);

            if (guardInfo != null) {
                // 提取守护目标
                int target = extractTargetNumber(guardInfo);
                if (target > 0) {
                    Player targetPlayer = state.getPlayerBySeat(target);
                    String targetRole = targetPlayer != null ? targetPlayer.getRole().getDisplayName() : "未知";
                    System.out.printf("  %d号（%s） 守护 %d号（%s）%n",
                            guard.getSeatNumber(),
                            getRoleDisplayName(guard),
                            target,
                            targetRole);
                }
            }
        }
    }

    /**
     * 打印狼人行动
     */
    private void printWolfAction(int day) {
        List<Player> wolves = state.getPlayers().stream()
                .filter(p -> p.getRole().isWolf())
                .collect(Collectors.toList());

        if (wolves.isEmpty()) return;

        // 从狼人已知信息中查找刀人记录
        String wolfInfo = wolves.stream()
                .flatMap(w -> w.getKnownInfo().stream())
                .filter(info -> info.contains("第" + day + "夜刀了"))
                .findFirst()
                .orElse(null);

        if (wolfInfo != null) {
            int target = extractTargetNumber(wolfInfo);
            if (target > 0) {
                Player targetPlayer = state.getPlayerBySeat(target);
                String targetRole = targetPlayer != null ? targetPlayer.getRole().getDisplayName() : "未知";
                
                // 打印所有狼人
                String wolfList = wolves.stream()
                        .map(w -> w.getSeatNumber() + "号（" + w.getRole().getDisplayName() + "）")
                        .collect(Collectors.joining("、"));
                
                System.out.printf("  狼人（%s） 刀杀 %d号（%s）%n",
                        wolfList,
                        target,
                        targetRole);
            }
        }
    }

    /**
     * 打印预言家行动
     */
    private void printSeerAction(int day) {
        Player seer = state.getPlayers().stream()
                .filter(p -> p.getRole() == Role.SEER)
                .findFirst()
                .orElse(null);

        if (seer == null) return;

        String seerInfo = seer.getKnownInfo().stream()
                .filter(info -> info.contains("第" + day + "夜查验") && !info.contains("额外"))
                .findFirst()
                .orElse(null);

        if (seerInfo != null) {
            int target = extractTargetNumber(seerInfo);
            if (target > 0) {
                Player targetPlayer = state.getPlayerBySeat(target);
                String targetRole = targetPlayer != null ? targetPlayer.getRole().getDisplayName() : "未知";
                String result = targetPlayer != null ? (targetPlayer.getRole().isWolf() ? "狼人" : "好人") : "未知";
                
                System.out.printf("  %d号（预言家） 查验 %d号（%s）- 结果：%s%n",
                        seer.getSeatNumber(),
                        target,
                        targetRole,
                        result);
            }
        }
    }

    /**
     * 打印额外查验行动
     */
    private void printExtraSeerAction(int day) {
        String extraSeerInfo = state.getPlayers().stream()
                .flatMap(p -> p.getKnownInfo().stream())
                .filter(info -> info.contains("第" + day + "夜（额外查验）"))
                .findFirst()
                .orElse(null);

        if (extraSeerInfo != null) {
            int target = extractTargetNumber(extraSeerInfo);
            if (target > 0) {
                Player targetPlayer = state.getPlayerBySeat(target);
                String targetRole = targetPlayer != null ? targetPlayer.getRole().getDisplayName() : "未知";
                String result = targetPlayer != null ? (targetPlayer.getRole().isWolf() ? "狼人" : "好人") : "未知";
                
                // 查找是谁进行的额外查验
                Player extraSeer = state.getPlayers().stream()
                        .filter(p -> p.getKnownInfo().contains(extraSeerInfo))
                        .findFirst()
                        .orElse(null);
                
                if (extraSeer != null) {
                    System.out.printf("  %d号（%s） 额外查验 %d号（%s）- 结果：%s%n",
                            extraSeer.getSeatNumber(),
                            getRoleDisplayName(extraSeer),
                            target,
                            targetRole,
                            result);
                }
            }
        }
    }

    /**
     * 打印女巫行动
     */
    private void printWitchAction(int day) {
        Player witch = state.getPlayers().stream()
                .filter(p -> p.getRole() == Role.WITCH)
                .findFirst()
                .orElse(null);

        if (witch == null) return;

        // 查找解药使用
        String saveInfo = witch.getKnownInfo().stream()
                .filter(info -> info.contains("第" + day + "夜用解药救了"))
                .findFirst()
                .orElse(null);

        if (saveInfo != null) {
            int target = extractTargetNumber(saveInfo);
            if (target > 0) {
                Player targetPlayer = state.getPlayerBySeat(target);
                String targetRole = targetPlayer != null ? targetPlayer.getRole().getDisplayName() : "未知";
                System.out.printf("  %d号（女巫） 使用解药救 %d号（%s）%n",
                        witch.getSeatNumber(),
                        target,
                        targetRole);
            }
        }

        // 查找毒药使用
        String poisonInfo = witch.getKnownInfo().stream()
                .filter(info -> info.contains("第" + day + "夜用毒药毒了"))
                .findFirst()
                .orElse(null);

        if (poisonInfo != null) {
            int target = extractTargetNumber(poisonInfo);
            if (target > 0) {
                Player targetPlayer = state.getPlayerBySeat(target);
                String targetRole = targetPlayer != null ? targetPlayer.getRole().getDisplayName() : "未知";
                System.out.printf("  %d号（女巫） 使用毒药毒杀 %d号（%s）%n",
                        witch.getSeatNumber(),
                        target,
                        targetRole);
            }
        }
    }

    /**
     * 打印额外毒药行动
     */
    private void printExtraPoisonAction(int day) {
        String extraPoisonInfo = state.getPlayers().stream()
                .flatMap(p -> p.getKnownInfo().stream())
                .filter(info -> info.contains("第" + day + "夜使用额外毒药毒了"))
                .findFirst()
                .orElse(null);

        if (extraPoisonInfo != null) {
            int target = extractTargetNumber(extraPoisonInfo);
            if (target > 0) {
                Player targetPlayer = state.getPlayerBySeat(target);
                String targetRole = targetPlayer != null ? targetPlayer.getRole().getDisplayName() : "未知";
                
                Player extraPoisonUser = state.getPlayers().stream()
                        .filter(p -> p.getKnownInfo().contains(extraPoisonInfo))
                        .findFirst()
                        .orElse(null);
                
                if (extraPoisonUser != null) {
                    System.out.printf("  %d号（%s） 使用额外毒药毒杀 %d号（%s）%n",
                            extraPoisonUser.getSeatNumber(),
                            getRoleDisplayName(extraPoisonUser),
                            target,
                            targetRole);
                }
            }
        }
    }

    /**
     * 打印夜晚死亡信息
     */
    private void printNightDeaths(int day) {
        List<GameRecord> nightDeaths = state.getRecords().stream()
                .filter(r -> r.getDayNumber() == day 
                        && r.getType() == GameRecord.RecordType.DEATH
                        && r.getContent().contains("夜晚"))
                .collect(Collectors.toList());

        if (!nightDeaths.isEmpty()) {
            for (GameRecord record : nightDeaths) {
                Player player = state.getPlayerBySeat(record.getPlayerSeat());
                String role = player != null ? player.getRole().getDisplayName() : "未知";
                System.out.printf("  %d号（%s） 夜晚出局%n",
                        record.getPlayerSeat(),
                        role);
            }
        } else {
            System.out.println("  平安夜");
        }
    }

    /**
     * 打印白天阶段复盘
     */
    private void printDayPhaseReview(int day) {
        System.out.println("  （白天）");

        // 获取该天的所有记录
        List<GameRecord> dayRecords = state.getRecords().stream()
                .filter(r -> r.getDayNumber() == day)
                .collect(Collectors.toList());

        // 打印发言记录
        List<GameRecord> speeches = dayRecords.stream()
                .filter(r -> r.getType() == GameRecord.RecordType.SPEECH)
                .collect(Collectors.toList());

        if (!speeches.isEmpty()) {
            System.out.println("  发言：");
            for (GameRecord speech : speeches) {
                Player player = state.getPlayerBySeat(speech.getPlayerSeat());
                String role = player != null ? player.getRole().getDisplayName() : "未知";
                System.out.printf("    %d号（%s）：%s%n",
                        speech.getPlayerSeat(),
                        role,
                        speech.getContent().length() > 50 ? 
                                speech.getContent().substring(0, 50) + "..." : 
                                speech.getContent());
            }
        }

        // 打印投票记录
        List<GameRecord> votes = dayRecords.stream()
                .filter(r -> r.getType() == GameRecord.RecordType.VOTE)
                .collect(Collectors.toList());

        if (!votes.isEmpty()) {
            System.out.println("  投票：");
            for (GameRecord vote : votes) {
                Player voter = state.getPlayerBySeat(vote.getPlayerSeat());
                String voterRole = voter != null ? voter.getRole().getDisplayName() : "未知";
                int target = extractTargetNumber(vote.getContent());
                Player targetPlayer = state.getPlayerBySeat(target);
                String targetRole = targetPlayer != null ? targetPlayer.getRole().getDisplayName() : "未知";
                
                System.out.printf("    %d号（%s） 投票给 %d号（%s）%n",
                        vote.getPlayerSeat(),
                        voterRole,
                        target,
                        targetRole);
            }
        }

        // 打印放逐记录
        List<GameRecord> exiles = dayRecords.stream()
                .filter(r -> r.getType() == GameRecord.RecordType.DEATH 
                        && r.getContent().contains("投票放逐"))
                .collect(Collectors.toList());

        if (!exiles.isEmpty()) {
            System.out.println("  放逐：");
            for (GameRecord exile : exiles) {
                Player player = state.getPlayerBySeat(exile.getPlayerSeat());
                String role = player != null ? player.getRole().getDisplayName() : "未知";
                System.out.printf("    %d号（%s） 被投票放逐%n",
                        exile.getPlayerSeat(),
                        role);
            }
        }

        // 打印狼王开枪记录
        List<GameRecord> wolfKingShots = dayRecords.stream()
                .filter(r -> r.getType() == GameRecord.RecordType.DEATH 
                        && r.getContent().contains("被狼王带走"))
                .collect(Collectors.toList());

        if (!wolfKingShots.isEmpty()) {
            System.out.println("  狼王技能：");
            for (GameRecord shot : wolfKingShots) {
                Player player = state.getPlayerBySeat(shot.getPlayerSeat());
                String role = player != null ? player.getRole().getDisplayName() : "未知";
                System.out.printf("    %d号（%s） 被狼王带走%n",
                        shot.getPlayerSeat(),
                        role);
            }
        }
        
        // 如果没有放逐，打印平安夜
        if (exiles.isEmpty()) {
            System.out.println("  平安夜");
        }
    }

    /**
     * 从文本中提取目标座位号
     * 提取"号"字前面的数字
     */
    private int extractTargetNumber(String text) {
        try {
            // 查找"号"字的位置
            int haoIndex = text.indexOf("号");
            if (haoIndex > 0) {
                // 从"号"字往前找连续的数字
                int end = haoIndex - 1;
                int start = end;
                while (start >= 0 && Character.isDigit(text.charAt(start))) {
                    start--;
                }
                start++; // 回到第一个数字的位置
                
                if (start <= end) {
                    return Integer.parseInt(text.substring(start, end + 1));
                }
            }
        } catch (NumberFormatException e) {
            // 忽略
        }
        return -1;
    }

    /**
     * 获取玩家的角色显示名称（包括额外技能）
     */
    private String getRoleDisplayName(Player player) {
        String baseRole = player.getRole().getDisplayName();
        if (player.hasExtraSkill()) {
            return baseRole + "+" + player.getExtraSkill().getDisplayName();
        }
        return baseRole;
    }
}
