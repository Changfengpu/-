package zlf.langrensha.util;

import java.util.List;
import java.util.Scanner;

/**
 * 控制台工具类，提供统一的控制台输入输出方法
 */
public class ConsoleUtil {

    private static final Scanner scanner = new Scanner(System.in);
    private static final String DIVIDER = "════════════════════════════════════════";

    /**
     * 打印分割线
     */
    public static void printDivider() {
        System.out.println(DIVIDER);
    }

    /**
     * 打印标题（分割线+标题+分割线）
     */
    public static void printHeader(String title) {
        printDivider();
        System.out.println("  " + title);
        printDivider();
    }

    /**
     * 打印信息
     */
    public static void printInfo(String msg) {
        System.out.println("[信息] " + msg);
    }

    /**
     * 打印警告
     */
    public static void printWarning(String msg) {
        System.out.println("[警告] " + msg);
    }

    /**
     * 打印夜晚信息
     */
    public static void printNight(String msg) {
        System.out.println("[夜晚] " + msg);
    }

    /**
     * 打印白天信息
     */
    public static void printDay(String msg) {
        System.out.println("[白天] " + msg);
    }

    /**
     * 打印发言
     */
    public static void printSpeech(int seat, String content) {
        System.out.println("【" + seat + "号玩家发言】: " + content);
    }

    /**
     * 打印投票
     */
    public static void printVote(int seat, int target) {
        System.out.println(seat + "号玩家 → 投票给 " + target + "号玩家");
    }

    /**
     * 打印死亡信息
     */
    public static void printDeath(int seat, String reason) {
        System.out.println("[出局] " + seat + "号玩家出局（" + reason + "）");
    }

    /**
     * 等待玩家按回车继续
     */
    public static void waitForEnter() {
        System.out.println("按回车键继续...");
        scanner.nextLine();
    }

    /**
     * 读取玩家的数字输入，含范围校验和错误处理
     */
    public static int readIntInput(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                int value = Integer.parseInt(input);
                if (value >= min && value <= max) {
                    return value;
                }
                printWarning("请输入 " + min + " 到 " + max + " 之间的数字");
            } catch (NumberFormatException e) {
                printWarning("无效输入，请输入数字");
            }
        }
    }

    /**
     * 读取玩家的是/否输入
     */
    public static boolean readYesNo(String prompt) {
        while (true) {
            System.out.print(prompt + "（是/否）: ");
            String input = scanner.nextLine().trim();
            if (input.equals("是") || input.equalsIgnoreCase("y") || input.equalsIgnoreCase("yes")) {
                return true;
            }
            if (input.equals("否") || input.equalsIgnoreCase("n") || input.equalsIgnoreCase("no")) {
                return false;
            }
            printWarning("请输入 是/否 或 y/n");
        }
    }

    /**
     * 读取玩家从列表中的选择（显示编号列表，返回选择的索引）
     */
    public static int readChoice(String prompt, List<String> options) {
        System.out.println(prompt);
        for (int i = 0; i < options.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + options.get(i));
        }
        return readIntInput("请选择 (1-" + options.size() + "): ", 1, options.size()) - 1;
    }

    /**
     * 读取玩家的文本输入
     */
    public static String readStringInput(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    /**
     * 从有效座位号列表中读取玩家选择
     */
    public static int readSeatChoice(String prompt, List<Integer> validSeats) {
        System.out.println("可选座位号: " + validSeats.stream().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(", ")));
        while (true) {
            int choice = readIntInput(prompt, 1, 10);
            if (validSeats.contains(choice)) {
                return choice;
            }
            printWarning("无效选择，请从可选座位号中选择");
        }
    }
}
