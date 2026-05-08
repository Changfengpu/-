package zlf.langrensha;

import zlf.langrensha.ai.DeepSeekClient;
import zlf.langrensha.engine.GameEngine;
import zlf.langrensha.util.ConsoleUtil;
import zlf.langrensha.whospy.engine.SpyGameEngine;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * 游戏主入口 - 包含多个游戏
 */
public class Main {

    public static void main(String[] args) {
        try {
            printWelcome();

            // 配置检查
            if (!checkApiKey()) {
                return;
            }

            // 初始化 DeepSeek 客户端
            DeepSeekClient client = new DeepSeekClient();

            // 显示游戏选择菜单
            while (true) {
                int choice = showGameMenu();

                switch (choice) {
                    case 1:
                        // 狼人杀游戏
                        GameEngine langrenshaEngine = new GameEngine(client);
                        langrenshaEngine.startGame();
                        break;
                    case 2:
                        // 谁是卧底游戏
                        SpyGameEngine spyEngine = new SpyGameEngine(client);
                        spyEngine.startGame();
                        break;
                    case 3:
                        // 退出游戏
                        ConsoleUtil.printInfo("感谢游玩，再见！");
                        return;
                    default:
                        ConsoleUtil.printWarning("无效选择，请重新输入");
                }

                // 询问是否继续
                if (choice != 3) {
                    System.out.println();
                    ConsoleUtil.printDivider();
                    boolean continuePlay = ConsoleUtil.readYesNo("是否继续游玩其他游戏");
                    if (!continuePlay) {
                        ConsoleUtil.printInfo("感谢游玩，再见！");
                        break;
                    }
                }
            }

        } catch (Exception e) {
            System.err.println();
            System.err.println("════════════════════════════════════════");
            System.err.println("  游戏发生异常，已终止");
            System.err.println("  错误信息: " + e.getMessage());
            System.err.println("════════════════════════════════════════");
        } finally {
            System.out.println();
            System.out.println("════════════════════════════════════════");
            System.out.println("  感谢游玩！期待你的下次到来 ~");
            System.out.println("════════════════════════════════════════");
        }
    }

    /**
     * 显示游戏选择菜单
     *
     * @return 用户选择的游戏编号
     */
    private static int showGameMenu() {
        System.out.println();
        System.out.println("════════════════════════════════════════════════════════════");
        System.out.println("  🎮 请选择要游玩的游戏 🎮");
        System.out.println("════════════════════════════════════════════════════════════");
        System.out.println();
        System.out.println("  1. 🐺 狼人杀 - 奇迹商人板");
        System.out.println("     10人局，包含狼王、预言家、女巫、奇迹商人等角色");
        System.out.println();
        System.out.println("  2. 🕵️ 谁是卧底");
        System.out.println("     4人局，3个平民词 + 1个卧底词，找出卧底即可获胜");
        System.out.println();
        System.out.println("  3. 🚪 退出游戏");
        System.out.println();
        System.out.println("════════════════════════════════════════════════════════════");

        return ConsoleUtil.readIntInput("\n请选择游戏 (1-3): ", 1, 3);
    }

    /**
     * 打印欢迎界面
     */
    private static void printWelcome() {
        System.out.println();
        System.out.println("════════════════════════════════════════════════════════════");
        System.out.println("  ╦  ╔═╗╔╗╔╔═╗╦═╗╔═╗╔╗╔  ╔═╗╦ ╦╔═╗");
        System.out.println("  ║  ╠═╣║║║║ ╦╠╦╝║╣ ║║║  ╚═╗╠═╣╠═╣");
        System.out.println("  ╩═╝╩ ╩╝╚╝╚═╝╩╚═╚═╝╝╚╝  ╚═╝╩ ╩╩ ╩");
        System.out.println("        多 游 戏  平  台");
        System.out.println("════════════════════════════════════════════════════════════");
        System.out.println();
    }

    /**
     * 检查 API Key 是否已配置
     *
     * @return true 如果已正确配置，false 如果未配置
     */
    private static boolean checkApiKey() {
        Properties props = new Properties();
        try (InputStream is = Main.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (is == null) {
                System.err.println("[错误] 找不到 config.properties 配置文件！");
                return false;
            }
            props.load(is);
        } catch (IOException e) {
            System.err.println("[错误] 读取配置文件失败: " + e.getMessage());
            return false;
        }

        String apiKey = props.getProperty("deepseek.api.key", "").trim();
        if (apiKey.isEmpty() || "YOUR_API_KEY_HERE".equals(apiKey)) {
            System.out.println("════════════════════════════════════════════════════════════");
            System.out.println("  ⚠ DeepSeek API Key 尚未配置！");
            System.out.println();
            System.out.println("  请打开配置文件进行设置:");
            System.out.println("    src/main/resources/config.properties");
            System.out.println();
            System.out.println("  将 deepseek.api.key=YOUR_API_KEY_HERE");
            System.out.println("  修改为你的真实 API Key");
            System.out.println("════════════════════════════════════════════════════════════");
            return false;
        }

        return true;
    }
}
