package com.exam.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AI 服务 — 支持 DeepSeek 云 API 和 Ollama 本地模型
 *
 * 通过 ai.provider 配置切换：
 * - ollama:  本地 Ollama（默认 qwen2.5:7b-instruct），无需 API Key
 * - deepseek: DeepSeek 云端 API，需要 API Key
 *
 * 支持普通聊天、流式输出（SSE）和对话历史
 */
@Slf4j
@Service
public class DeepSeekService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${ai.provider:ollama}")
    private String provider;

    @Value("${ai.api.key:}")
    private String apiKey;

    @Value("${ai.api.url:https://api.deepseek.com/v1/chat/completions}")
    private String apiUrl;

    @Value("${ai.api.model:deepseek-chat}")
    private String apiModel;

    @Value("${ai.ollama.url:http://localhost:11434/v1/chat/completions}")
    private String ollamaUrl;

    @Value("${ai.ollama.model:qwen2.5:7b-instruct}")
    private String ollamaModel;

    /** 对话历史存储（简单内存存储，key=sessionId） */
    private final Map<String, List<Map<String, String>>> conversationHistory = new ConcurrentHashMap<>();

    /** 每个会话最大保留的历史轮次 */
    private static final int MAX_HISTORY_TURNS = 10;

    public DeepSeekService(RestTemplateBuilder builder) {
        this.restTemplate = builder
                .setConnectTimeout(Duration.ofSeconds(10))
                .setReadTimeout(Duration.ofSeconds(300))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    @PostConstruct
    public void init() {
        log.info("AI 服务初始化: provider={}, model={}, url={}",
                provider, getModel(), getApiUrl());
    }

    // ---- 动态配置 ----

    private String getApiUrl() {
        return "ollama".equals(provider) ? ollamaUrl : apiUrl;
    }

    private String getModel() {
        return "ollama".equals(provider) ? ollamaModel : apiModel;
    }

    private boolean needsAuth() {
        return !"ollama".equals(provider);
    }

    private String buildAuthError() {
        return "AI 服务尚未配置 API Key。" +
               "请在 application.yml 中设置 ai.api.key，或切换 ai.provider=ollama 使用本地模型。";
    }

    // ---- 对话历史管理 ----

    /**
     * 获取或创建会话历史
     */
    private List<Map<String, String>> getHistory(String sessionId) {
        return conversationHistory.computeIfAbsent(sessionId, k -> new ArrayList<>());
    }

    /**
     * 清理过期会话（可被定时任务调用）
     */
    public void cleanExpiredSessions() {
        // 简单实现：保留最近100个会话
        if (conversationHistory.size() > 100) {
            List<String> keys = new ArrayList<>(conversationHistory.keySet());
            for (int i = 0; i < keys.size() - 100; i++) {
                conversationHistory.remove(keys.get(i));
            }
        }
    }

    /**
     * 清除指定会话
     */
    public void clearSession(String sessionId) {
        conversationHistory.remove(sessionId);
    }

    // ---- 公共 API ----

    /**
     * AI 聊天（支持对话历史和上下文）
     *
     * @param userMessage  用户消息
     * @param systemPrompt 系统提示词
     * @param contextInfo  学生学习数据上下文
     * @param sessionId    会话ID（null表示无历史）
     * @return AI 回复
     */
    public String chat(String userMessage, String systemPrompt, List<String> contextInfo, String sessionId) {
        if (needsAuth() && (apiKey == null || apiKey.isEmpty())) {
            return buildAuthError();
        }

        try {
            ObjectNode requestBody = objectMapper.createObjectNode();
            requestBody.put("model", getModel());
            requestBody.put("temperature", 0.7);
            requestBody.put("max_tokens", 4096);

            ArrayNode messages = objectMapper.createArrayNode();

            // 系统消息
            ObjectNode sysMsg = objectMapper.createObjectNode();
            sysMsg.put("role", "system");
            sysMsg.put("content", buildSystemPrompt(systemPrompt, contextInfo));
            messages.add(sysMsg);

            // 对话历史
            List<Map<String, String>> history = sessionId != null ? getHistory(sessionId) : null;
            if (history != null && !history.isEmpty()) {
                for (Map<String, String> turn : history) {
                    if (turn.containsKey("user")) {
                        ObjectNode histUser = objectMapper.createObjectNode();
                        histUser.put("role", "user");
                        histUser.put("content", turn.get("user"));
                        messages.add(histUser);
                    }
                    if (turn.containsKey("assistant")) {
                        ObjectNode histAsst = objectMapper.createObjectNode();
                        histAsst.put("role", "assistant");
                        histAsst.put("content", turn.get("assistant"));
                        messages.add(histAsst);
                    }
                }
            }

            // 当前用户消息
            ObjectNode userMsg = objectMapper.createObjectNode();
            userMsg.put("role", "user");
            userMsg.put("content", userMessage);
            messages.add(userMsg);

            requestBody.set("messages", messages);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            if (needsAuth()) {
                headers.setBearerAuth(apiKey);
            }

            HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(requestBody), headers);
            ResponseEntity<String> response = restTemplate.exchange(getApiUrl(), HttpMethod.POST, entity, String.class);

            String reply = null;
            if (response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode choices = root.get("choices");
                if (choices != null && choices.size() > 0) {
                    reply = choices.get(0).get("message").get("content").asText();
                }
            }

            if (reply == null) {
                reply = "AI 返回为空，请稍后重试。";
            }

            // 保存对话历史
            if (sessionId != null) {
                history = getHistory(sessionId);
                Map<String, String> turn = new HashMap<>();
                turn.put("user", userMessage);
                turn.put("assistant", reply);
                history.add(turn);
                // 限制历史长度
                while (history.size() > MAX_HISTORY_TURNS) {
                    history.remove(0);
                }
            }

            return reply;
        } catch (Exception e) {
            log.error("AI API 调用失败 [provider={}, model={}]", provider, getModel(), e);
            throw new RuntimeException("AI 服务暂时不可用: " + e.getMessage());
        }
    }

    /**
     * AI 流式聊天（SSE）
     *
     * @param userMessage  用户消息
     * @param systemPrompt 系统提示词
     * @param contextInfo  学生学习数据上下文
     * @param sessionId    会话ID
     * @return SseEmitter
     */
    public SseEmitter chatStream(String userMessage, String systemPrompt, List<String> contextInfo, String sessionId) {
        SseEmitter emitter = new SseEmitter(180_000L); // 3分钟超时

        if (needsAuth() && (apiKey == null || apiKey.isEmpty())) {
            try {
                emitter.send(SseEmitter.event().name("message").data(buildAuthError()));
                emitter.complete();
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
            return emitter;
        }

        // 在单独的线程中执行
        new Thread(() -> {
            try {
                // 构建请求
                ObjectNode requestBody = objectMapper.createObjectNode();
                requestBody.put("model", getModel());
                requestBody.put("temperature", 0.7);
                requestBody.put("max_tokens", 4096);
                requestBody.put("stream", true);

                ArrayNode messages = objectMapper.createArrayNode();

                ObjectNode sysMsg = objectMapper.createObjectNode();
                sysMsg.put("role", "system");
                sysMsg.put("content", buildSystemPrompt(systemPrompt, contextInfo));
                messages.add(sysMsg);

                List<Map<String, String>> history = sessionId != null ? getHistory(sessionId) : null;
                if (history != null && !history.isEmpty()) {
                    for (Map<String, String> turn : history) {
                        if (turn.containsKey("user")) {
                            ObjectNode histUser = objectMapper.createObjectNode();
                            histUser.put("role", "user");
                            histUser.put("content", turn.get("user"));
                            messages.add(histUser);
                        }
                        if (turn.containsKey("assistant")) {
                            ObjectNode histAsst = objectMapper.createObjectNode();
                            histAsst.put("role", "assistant");
                            histAsst.put("content", turn.get("assistant"));
                            messages.add(histAsst);
                        }
                    }
                }

                ObjectNode userMsg = objectMapper.createObjectNode();
                userMsg.put("role", "user");
                userMsg.put("content", userMessage);
                messages.add(userMsg);

                requestBody.set("messages", messages);

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                if (needsAuth()) {
                    headers.setBearerAuth(apiKey);
                }

                HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(requestBody), headers);

                // 使用 RestTemplate 的 execute 方法处理流式响应
                StringBuilder fullReply = new StringBuilder();
                restTemplate.execute(getApiUrl(), HttpMethod.POST,
                    request -> {
                        request.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                        if (needsAuth()) {
                            request.getHeaders().setBearerAuth(apiKey);
                        }
                        request.getBody().write(objectMapper.writeValueAsBytes(requestBody));
                    },
                    response -> {
                        try (java.io.BufferedReader reader = new java.io.BufferedReader(
                                new java.io.InputStreamReader(response.getBody()))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (line.startsWith("data: ")) {
                                    String data = line.substring(6);
                                    if ("[DONE]".equals(data)) {
                                        break;
                                    }
                                    try {
                                        JsonNode chunk = objectMapper.readTree(data);
                                        JsonNode choices = chunk.get("choices");
                                        if (choices != null && choices.size() > 0) {
                                            JsonNode delta = choices.get(0).get("delta");
                                            if (delta != null && delta.has("content")) {
                                                String content = delta.get("content").asText();
                                                fullReply.append(content);
                                                emitter.send(SseEmitter.event().name("message").data(content));
                                            }
                                        }
                                    } catch (Exception ignored) {
                                        // 跳过解析失败的行
                                    }
                                }
                            }
                        }
                        return null;
                    });

                // 保存历史
                if (sessionId != null && fullReply.length() > 0) {
                    List<Map<String, String>> hist = getHistory(sessionId);
                    Map<String, String> turn = new HashMap<>();
                    turn.put("user", userMessage);
                    turn.put("assistant", fullReply.toString());
                    hist.add(turn);
                    while (hist.size() > MAX_HISTORY_TURNS) {
                        hist.remove(0);
                    }
                }

                emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                emitter.complete();
            } catch (Exception e) {
                log.error("AI 流式调用失败 [provider={}, model={}]", provider, getModel(), e);
                try {
                    emitter.send(SseEmitter.event().name("error").data("AI 服务暂时不可用: " + e.getMessage()));
                    emitter.complete();
                } catch (IOException ex) {
                    emitter.completeWithError(ex);
                }
            }
        }).start();

        return emitter;
    }

    /**
     * AI 辅助批改主观题
     *
     * @return Map { suggestedScore, reasoning, suggestion, detailedFeedback }
     */
    public Map<String, Object> gradeSubjectiveQuestion(String questionContent, String correctAnswer,
                                                        String studentAnswer, Double maxScore) {
        if (needsAuth() && (apiKey == null || apiKey.isEmpty())) {
            Map<String, Object> fallback = new java.util.LinkedHashMap<>();
            fallback.put("suggestedScore", maxScore * 0.6);
            fallback.put("reasoning", "AI 服务未配置 API Key，使用默认评分");
            fallback.put("suggestion", "请教师手动评分");
            fallback.put("detailedFeedback", "");
            return fallback;
        }

        String prompt = String.format(
            "你是一位经验丰富的阅卷老师。请认真批改以下简答题，给出详细、公正的评分反馈。\n\n" +
            "【题目】%s\n" +
            "【参考答案】%s\n" +
            "【学生答案】%s\n" +
            "【满分】%.1f 分\n\n" +
            "请按以下 JSON 格式返回评分结果（不要包含其他文字）：\n" +
            "{\"suggestedScore\": 数字(0到满分之间), " +
            "\"reasoning\": \"评分理由（详细说明得分点和失分原因）\", " +
            "\"suggestion\": \"改进建议（具体指出如何提升）\", " +
            "\"detailedFeedback\": \"逐条分析：哪些部分回答得好，哪些部分不足，如何改进\"}",
            questionContent, correctAnswer != null ? correctAnswer : "无参考答案",
            studentAnswer != null ? studentAnswer : "未作答", maxScore);

        try {
            String aiReply = callAI(prompt, "你是一个严格的阅卷老师。请给出详细、公正的评分反馈。", 0.3, 1000);
            return parseGradingResult(aiReply, maxScore);
        } catch (Exception e) {
            log.error("AI 批改调用失败 [provider={}, model={}]", provider, getModel(), e);
        }

        Map<String, Object> fallback = new java.util.LinkedHashMap<>();
        fallback.put("suggestedScore", maxScore * 0.6);
        fallback.put("reasoning", "AI 服务暂时不可用，给出默认评分");
        fallback.put("suggestion", "请教师手动复核评分");
        fallback.put("detailedFeedback", "");
        return fallback;
    }

    /**
     * 通用 AI 调用（内部方法）
     */
    public String callAI(String userMessage, String systemPrompt, double temperature, int maxTokens) {
        if (needsAuth() && (apiKey == null || apiKey.isEmpty())) {
            return buildAuthError();
        }

        try {
            ObjectNode requestBody = objectMapper.createObjectNode();
            requestBody.put("model", getModel());
            requestBody.put("temperature", temperature);
            requestBody.put("max_tokens", maxTokens);

            ArrayNode messages = objectMapper.createArrayNode();

            ObjectNode sysMsg = objectMapper.createObjectNode();
            sysMsg.put("role", "system");
            sysMsg.put("content", systemPrompt);
            messages.add(sysMsg);

            ObjectNode userMsg = objectMapper.createObjectNode();
            userMsg.put("role", "user");
            userMsg.put("content", userMessage);
            messages.add(userMsg);

            requestBody.set("messages", messages);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            if (needsAuth()) {
                headers.setBearerAuth(apiKey);
            }

            HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(requestBody), headers);
            ResponseEntity<String> response = restTemplate.exchange(getApiUrl(), HttpMethod.POST, entity, String.class);

            if (response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode choices = root.get("choices");
                if (choices != null && choices.size() > 0) {
                    return choices.get(0).get("message").get("content").asText();
                }
            }
            return "AI 返回为空，请稍后重试。";
        } catch (Exception e) {
            log.error("AI 调用失败 [provider={}, model={}]", provider, getModel(), e);
            throw new RuntimeException("AI 服务暂时不可用: " + e.getMessage());
        }
    }

    // ---- 内部方法 ----

    /**
     * 构建增强系统提示词
     */
    private String buildSystemPrompt(String basePrompt, List<String> contextInfo) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是「学析助手」——一位经验丰富、耐心细致的学习分析导师。\n\n");
        sb.append("你的核心能力：\n");
        sb.append("1. 深度分析学生的考试数据和学习行为，找出隐藏的问题模式\n");
        sb.append("2. 给出具体、可操作的学习建议，而非泛泛而谈\n");
        sb.append("3. 用数据说话——引用学生的真实成绩、错题分布来支撑你的分析\n");
        sb.append("4. 针对不同学生的情况给出个性化方案，因材施教\n\n");
        sb.append("回答原则：\n");
        sb.append("- 回答要详尽、深入、有针对性，不要用模板化的套话\n");
        sb.append("- 用鼓励的语气，但也要诚实指出问题\n");
        sb.append("- 给出可执行的行动计划，而非空泛的建议\n");
        sb.append("- 善用结构化格式（标题、列表、对比）让分析更清晰\n");
        sb.append("- 中文回答，语气亲切专业\n");

        if (basePrompt != null && !basePrompt.isEmpty()) {
            sb.append("\n---\n当前角色：").append(basePrompt);
        }

        if (contextInfo != null && !contextInfo.isEmpty()) {
            sb.append("\n\n---\n📊 该学生的学习数据：\n");
            for (String info : contextInfo) {
                sb.append("- ").append(info).append("\n");
            }
            sb.append("\n请基于以上真实数据进行分析，在回答中引用具体数字。");
        }

        return sb.toString();
    }

    /**
     * 解析评分结果
     */
    private Map<String, Object> parseGradingResult(String content, Double maxScore) {
        try {
            String json = extractJson(content);
            JsonNode resultNode = objectMapper.readTree(json);
            Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("suggestedScore", Math.min(maxScore,
                    Math.max(0, resultNode.get("suggestedScore").asDouble())));
            result.put("reasoning", resultNode.has("reasoning") ? resultNode.get("reasoning").asText("评分完成") : "评分完成");
            result.put("suggestion", resultNode.has("suggestion") ? resultNode.get("suggestion").asText("请继续努力") : "请继续努力");
            result.put("detailedFeedback", resultNode.has("detailedFeedback") ? resultNode.get("detailedFeedback").asText("") : "");
            return result;
        } catch (Exception e) {
            log.warn("AI 评分 JSON 解析失败，原始内容: {}", content);
            Map<String, Object> fallback = new java.util.LinkedHashMap<>();
            fallback.put("suggestedScore", maxScore * 0.6);
            fallback.put("reasoning", "AI 返回格式异常，使用默认评分");
            fallback.put("suggestion", "请教师手动复核");
            fallback.put("detailedFeedback", content);
            return fallback;
        }
    }

    /**
     * 从 AI 回复中提取 JSON
     */
    public static String extractJson(String content) {
        if (content == null || content.isEmpty()) return "{}";
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return content.substring(start, end + 1);
        }
        return content;
    }
}
