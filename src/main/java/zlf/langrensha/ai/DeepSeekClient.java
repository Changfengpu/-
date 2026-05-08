package zlf.langrensha.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Properties;

/**
 * DeepSeek API 客户端
 * 使用 Java 内置 HttpClient 调用 DeepSeek Chat Completions API
 */
public class DeepSeekClient {

    private final String apiKey;
    private final String apiUrl;
    private final String model;
    private final int maxTokens;
    private final double temperature;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    private static final int MAX_RETRIES = 3;
    private static final long RETRY_INTERVAL_MS = 2000;
    private static final int TIMEOUT_SECONDS = 30;

    /**
     * 构造函数，从 config.properties 读取 API 配置
     */
    public DeepSeekClient() {
        Properties props = new Properties();
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("config.properties")) {
            if (is == null) {
                throw new RuntimeException("找不到 config.properties 配置文件");
            }
            props.load(is);
        } catch (IOException e) {
            throw new RuntimeException("读取配置文件失败: " + e.getMessage(), e);
        }

        this.apiKey = props.getProperty("deepseek.api.key");
        this.apiUrl = props.getProperty("deepseek.api.url");
        this.model = props.getProperty("deepseek.model", "deepseek-chat");
        this.maxTokens = Integer.parseInt(props.getProperty("deepseek.max.tokens", "500"));
        this.temperature = Double.parseDouble(props.getProperty("deepseek.temperature", "0.7"));

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(TIMEOUT_SECONDS))
                .build();
        this.objectMapper = new ObjectMapper();

        System.out.println("[DeepSeekClient] 初始化完成，模型: " + model + ", API地址: " + apiUrl);
    }

    /**
     * 发送聊天请求并返回AI的文本回复
     *
     * @param systemPrompt 系统提示词
     * @param userPrompt   用户提示词
     * @return AI 回复的文本内容
     */
    public String chat(String systemPrompt, String userPrompt) {
        String requestBody = buildRequestBody(systemPrompt, userPrompt);

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(apiUrl))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + apiKey)
                        .timeout(Duration.ofSeconds(TIMEOUT_SECONDS))
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() == 200) {
                    String result = parseResponse(response.body());
                    if (result != null && !result.isBlank()) {
                        return result;
                    }
                    System.err.println("[DeepSeekClient] 第" + attempt + "次请求：响应内容为空");
                } else {
                    System.err.println("[DeepSeekClient] 第" + attempt + "次请求失败，HTTP状态码: "
                            + response.statusCode() + ", 响应: " + response.body());
                }
            } catch (IOException e) {
                System.err.println("[DeepSeekClient] 第" + attempt + "次请求IO异常: " + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("[DeepSeekClient] 请求被中断");
                return null;
            } catch (Exception e) {
                System.err.println("[DeepSeekClient] 第" + attempt + "次请求异常: " + e.getMessage());
            }

            // 非最后一次重试，等待后再重试
            if (attempt < MAX_RETRIES) {
                try {
                    System.out.println("[DeepSeekClient] 等待" + RETRY_INTERVAL_MS + "ms后重试...");
                    Thread.sleep(RETRY_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
        }

        System.err.println("[DeepSeekClient] 所有" + MAX_RETRIES + "次重试均失败");
        return null;
    }

    /**
     * 构建请求JSON体
     */
    private String buildRequestBody(String systemPrompt, String userPrompt) {
        try {
            ObjectNode root = objectMapper.createObjectNode();
            root.put("model", model);

            ArrayNode messages = objectMapper.createArrayNode();

            ObjectNode systemMsg = objectMapper.createObjectNode();
            systemMsg.put("role", "system");
            systemMsg.put("content", systemPrompt);
            messages.add(systemMsg);

            ObjectNode userMsg = objectMapper.createObjectNode();
            userMsg.put("role", "user");
            userMsg.put("content", userPrompt);
            messages.add(userMsg);

            root.set("messages", messages);
            root.put("max_tokens", maxTokens);
            root.put("temperature", temperature);

            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            throw new RuntimeException("构建请求体失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解析API响应，提取 choices[0].message.content
     */
    private String parseResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choices = root.get("choices");
            if (choices != null && choices.isArray() && !choices.isEmpty()) {
                JsonNode firstChoice = choices.get(0);
                JsonNode message = firstChoice.get("message");
                if (message != null) {
                    JsonNode content = message.get("content");
                    if (content != null) {
                        return content.asText().trim();
                    }
                }
            }
            System.err.println("[DeepSeekClient] 响应格式异常: " + responseBody);
            return null;
        } catch (Exception e) {
            System.err.println("[DeepSeekClient] 解析响应失败: " + e.getMessage());
            return null;
        }
    }
}
