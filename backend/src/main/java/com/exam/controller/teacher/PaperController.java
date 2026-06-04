package com.exam.controller.teacher;

import com.exam.annotation.OperationLog;
import com.exam.common.PageResult;
import org.springframework.security.access.prepost.PreAuthorize;
import com.exam.common.Result;
import com.exam.dto.PaperDTO;
import com.exam.dto.RandomPaperDTO;
import com.exam.entity.Paper;
import com.exam.entity.PaperQuestion;
import com.exam.entity.Question;
import com.exam.service.DeepSeekService;
import com.exam.service.PaperService;
import com.exam.service.QuestionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 试卷管理控制器
 */
@Api(tags = "试卷管理")
@Slf4j
@Validated
@RestController
@RequestMapping("/api/papers")
@PreAuthorize("hasRole('TEACHER')")
public class PaperController {

    @Autowired
    private PaperService paperService;

    @Autowired
    private QuestionService questionService;

    @Autowired
    private DeepSeekService deepSeekService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 获取试卷列表
     */
    @ApiOperation("获取试卷列表")
    @GetMapping
    public Result<PageResult<Paper>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        PageResult<Paper> result = paperService.getPage(page, size, status, keyword);
        return Result.success(result);
    }

    /**
     * 获取试卷详情
     */
    @ApiOperation("获取试卷详情")
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        Paper paper = paperService.getPaperDetail(id);
        List<PaperQuestion> questions = paperService.getPaperQuestions(id);

        Map<String, Object> result = new HashMap<>();
        result.put("paper", paper);
        result.put("questions", questions);

        return Result.success(result);
    }

    /**
     * 创建试卷（手动组卷）
     */
    @OperationLog(module = "试卷管理", operation = "创建试卷")
    @ApiOperation("创建试卷")
    @PostMapping
    public Result<Paper> create(@RequestBody @Valid PaperDTO dto, HttpServletRequest request) {
        Long creatorId = (Long) request.getAttribute("userId");
        Paper paper = paperService.createPaper(dto, creatorId);
        return Result.success("创建成功", paper);
    }

    /**
     * 随机组卷
     */
    @OperationLog(module = "试卷管理", operation = "随机组卷")
    @ApiOperation("随机组卷")
    @PostMapping("/random")
    public Result<Paper> createRandom(@RequestBody @Valid RandomPaperDTO dto, HttpServletRequest request) {
        Long creatorId = (Long) request.getAttribute("userId");
        Paper paper = paperService.createRandomPaper(dto, creatorId);
        return Result.success("组卷成功", paper);
    }

    /**
     * 发布试卷
     */
    @OperationLog(module = "试卷管理", operation = "发布试卷")
    @ApiOperation("发布试卷")
    @PutMapping("/{id}/publish")
    public Result<Void> publish(@PathVariable Long id) {
        paperService.publishPaper(id);
        return Result.success("发布成功", null);
    }

    /**
     * 删除试卷
     */
    @OperationLog(module = "试卷管理", operation = "删除试卷")
    @ApiOperation("删除试卷")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        paperService.deletePaper(id);
        return Result.success("删除成功", null);
    }

    // ==================== AI 智能组卷 ====================

    @OperationLog(module = "试卷管理", operation = "AI智能组卷")
    @ApiOperation("AI智能组卷 — 输入课程名称，自动选题生成试卷")
    @PostMapping("/ai-generate")
    public Result<Map<String, Object>> aiGeneratePaper(
            @RequestBody Map<String, String> req,
            HttpServletRequest request) {
        Long creatorId = (Long) request.getAttribute("userId");
        String courseName = req.getOrDefault("courseName", "").trim();
        if (courseName.isEmpty()) {
            return Result.error("请输入课程名称");
        }

        int duration = parseIntOrDefault(req.get("duration"), 120);
        int totalScore = parseIntOrDefault(req.get("totalScore"), 100);

        // 1. 搜索与课程相关的题目
        List<Question> allQuestions = questionService.list();
        List<Question> matchedQuestions = allQuestions.stream()
                .filter(q -> q.getContent() != null && q.getContent().contains(courseName))
                .collect(Collectors.toList());

        // 如果精确匹配太少，用更宽松的匹配
        if (matchedQuestions.size() < 10) {
            // 尝试用课程名中的关键词匹配
            String[] keywords = courseName.split("[\\s,，、]+");
            Set<Long> matchedIds = matchedQuestions.stream().map(Question::getId).collect(Collectors.toSet());
            for (String keyword : keywords) {
                if (keyword.length() < 2) continue;
                for (Question q : allQuestions) {
                    if (!matchedIds.contains(q.getId()) && q.getContent() != null
                            && q.getContent().contains(keyword)) {
                        matchedQuestions.add(q);
                        matchedIds.add(q.getId());
                    }
                }
            }
        }

        // 如果还是没有足够题目，使用全部题目
        if (matchedQuestions.size() < 5) {
            matchedQuestions = new ArrayList<>(allQuestions);
            log.warn("课程「{}」匹配题目不足，使用全部题库（{}道）", courseName, allQuestions.size());
        }

        log.info("AI组卷：课程「{}」匹配到 {} 道题目", courseName, matchedQuestions.size());

        // 2. 统计可用题目（按题型和难度分组）
        Map<String, Map<String, Long>> questionStats = new LinkedHashMap<>();
        for (Question q : matchedQuestions) {
            questionStats.computeIfAbsent(q.getType(), k -> new LinkedHashMap<>())
                    .merge(q.getDifficulty(), 1L, Long::sum);
        }

        // 3. 构建 AI prompt
        StringBuilder statsStr = new StringBuilder();
        for (Map.Entry<String, Map<String, Long>> entry : questionStats.entrySet()) {
            String typeName = formatQuestionType(entry.getKey());
            statsStr.append(String.format("\n- %s：共 %d 道", typeName,
                    entry.getValue().values().stream().mapToLong(Long::longValue).sum()));
            for (Map.Entry<String, Long> diff : entry.getValue().entrySet()) {
                statsStr.append(String.format("（%s %d道）", formatDifficulty(diff.getKey()), diff.getValue()));
            }
        }

        String prompt = String.format(
            "你是一位资深教育测量专家。请根据以下题库情况，为「%s」课程设计一套科学的考试方案。\n\n" +
            "## 考试要求\n" +
            "- 考试时长：%d 分钟\n" +
            "- 总分：%d 分\n\n" +
            "## 可用题库\n%s\n\n" +
            "## 任务\n" +
            "请设计一套科学合理的试卷方案，包含多种题型。\n\n" +
            "请用 JSON 格式返回（不要包含其他文字）：\n" +
            "{\n" +
            "  \"paperTitle\": \"试卷标题（包含课程名，如「%s期末测试」）\",\n" +
            "  \"sections\": [\n" +
            "    {\"type\": \"SINGLE\", \"count\": 题数, \"scorePerQuestion\": 每题分值, \"difficulty\": \"如 EASY:4,MEDIUM:4,HARD:2\"},\n" +
            "    {\"type\": \"MULTIPLE\", \"count\": 题数, \"scorePerQuestion\": 每题分值, \"difficulty\": \"难度配比\"},\n" +
            "    {\"type\": \"JUDGE\", \"count\": 题数, \"scorePerQuestion\": 每题分值, \"difficulty\": \"难度配比\"},\n" +
            "    {\"type\": \"SHORT_ANSWER\", \"count\": 题数, \"scorePerQuestion\": 每题分值, \"difficulty\": \"难度配比\"}\n" +
            "  ],\n" +
            "  \"totalQuestions\": 总题数,\n" +
            "  \"totalScore\": 总分（需等于 %d）,\n" +
            "  \"advice\": \"出卷说明（50字内，解释设计思路）\"\n" +
            "}\n\n" +
            "要求：\n" +
            "1. 至少包含单选题和其他1-2种题型\n" +
            "2. 难度比例合理（基础:中等:困难 ≈ 5:3:2）\n" +
            "3. 各题型分数之和必须等于 %d 分\n" +
            "4. 题目数量不能超过题库实际可用数量\n" +
            "5. 不需要 FILL（填空题），用 JUDGE（判断题）或 SHORT_ANSWER（简答题）替代",
            courseName, duration, totalScore, statsStr.toString(),
            courseName, totalScore, totalScore);

        try {
            String aiReply = deepSeekService.chat(prompt,
                    "你是资深教育测量专家。请严格按照JSON格式返回组卷方案。", null, null);
            Map<String, Object> plan = parseAIJson(aiReply);

            // 4. 根据 AI 方案随机抽题并创建试卷
            String paperTitle = (String) plan.getOrDefault("paperTitle", courseName + "测试");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> sections = (List<Map<String, Object>>) plan.get("sections");
            if (sections == null || sections.isEmpty()) {
                return Result.error("AI 未能生成有效的组卷方案，请重试");
            }

            // 按题型分组可用题目
            Map<String, List<Question>> questionsByType = new LinkedHashMap<>();
            for (Question q : matchedQuestions) {
                questionsByType.computeIfAbsent(q.getType(), k -> new ArrayList<>()).add(q);
            }

            List<Long> selectedQuestionIds = new ArrayList<>();
            List<Double> selectedScores = new ArrayList<>();
            Random random = new Random();

            for (Map<String, Object> section : sections) {
                String type = (String) section.get("type");
                int count = ((Number) section.get("count")).intValue();
                double scorePerQ = ((Number) section.get("scorePerQuestion")).doubleValue();
                String difficultyStr = (String) section.get("difficulty");

                List<Question> available = questionsByType.getOrDefault(type, Collections.emptyList());
                if (available.isEmpty()) {
                    log.warn("题型 {} 没有可用题目，跳过", type);
                    continue;
                }

                // 按难度配比抽题
                Map<String, Integer> diffCount = parseDifficultyCount(difficultyStr, count);
                List<Question> selected = selectQuestionsByDifficulty(available, diffCount, random);

                // 如果按难度选不够，随机补充
                Set<Long> selectedIds = selected.stream().map(Question::getId).collect(Collectors.toSet());
                if (selected.size() < count) {
                    for (Question q : available) {
                        if (selected.size() >= count) break;
                        if (!selectedIds.contains(q.getId())) {
                            selected.add(q);
                            selectedIds.add(q.getId());
                        }
                    }
                }

                for (Question q : selected) {
                    selectedQuestionIds.add(q.getId());
                    selectedScores.add(scorePerQ);
                }
            }

            if (selectedQuestionIds.isEmpty()) {
                return Result.error("没有匹配到足够的题目，请扩充题库或更换课程名称");
            }

            // 5. 创建试卷
            PaperDTO dto = new PaperDTO();
            dto.setTitle(paperTitle);
            dto.setDuration(duration);
            dto.setQuestionIds(selectedQuestionIds);
            dto.setScores(selectedScores);

            Paper paper = paperService.createPaper(dto, creatorId);

            // 返回结果
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("paper", paper);
            result.put("plan", plan);
            result.put("questionCount", selectedQuestionIds.size());
            result.put("matchedTotal", matchedQuestions.size());
            return Result.success("AI 组卷成功", result);

        } catch (Exception e) {
            log.error("AI 组卷失败", e);
            return Result.error("AI 组卷失败：" + e.getMessage() + "。请检查题库是否充足，或稍后重试。");
        }
    }

    /** 解析难度配比字符串 "EASY:4,MEDIUM:4,HARD:2" */
    private Map<String, Integer> parseDifficultyCount(String diffStr, int totalCount) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (diffStr == null || diffStr.isEmpty()) return result;
        for (String part : diffStr.split("[,，]")) {
            String[] kv = part.trim().split("[:：]");
            if (kv.length == 2) {
                try {
                    result.put(kv[0].trim().toUpperCase(), Integer.parseInt(kv[1].trim()));
                } catch (NumberFormatException ignored) {}
            }
        }
        // 如果解析出的数量总和少于要求，不做额外处理（后面有随机补充逻辑）
        return result;
    }

    /** 按难度配比选择题 */
    private List<Question> selectQuestionsByDifficulty(List<Question> pool, Map<String, Integer> diffCount, Random random) {
        List<Question> result = new ArrayList<>();
        Map<String, List<Question>> byDiff = new LinkedHashMap<>();
        for (Question q : pool) {
            byDiff.computeIfAbsent(q.getDifficulty(), k -> new ArrayList<>()).add(q);
        }

        for (Map.Entry<String, Integer> entry : diffCount.entrySet()) {
            List<Question> candidates = byDiff.getOrDefault(entry.getKey(), Collections.emptyList());
            List<Question> shuffled = new ArrayList<>(candidates);
            Collections.shuffle(shuffled, random);
            int n = Math.min(entry.getValue(), shuffled.size());
            result.addAll(shuffled.subList(0, n));
        }
        return result;
    }

    private int parseIntOrDefault(String val, int defaultVal) {
        if (val == null || val.isEmpty()) return defaultVal;
        try { return Integer.parseInt(val); } catch (NumberFormatException e) { return defaultVal; }
    }

    private Map<String, Object> parseAIJson(String aiReply) {
        if (aiReply == null || aiReply.isEmpty()) return new LinkedHashMap<>();
        try {
            String json = aiReply;
            int start = aiReply.indexOf('{');
            int end = aiReply.lastIndexOf('}');
            if (start >= 0 && end > start) {
                json = aiReply.substring(start, end + 1);
            }
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            log.warn("AI 返回 JSON 解析失败: {}", aiReply);
            return new LinkedHashMap<>();
        }
    }

    private String formatQuestionType(String type) {
        return Map.of(
            "SINGLE", "单选题", "MULTIPLE", "多选题", "JUDGE", "判断题",
            "FILL", "填空题", "SHORT_ANSWER", "简答题"
        ).getOrDefault(type, type);
    }

    private String formatDifficulty(String diff) {
        return Map.of("EASY", "简单", "MEDIUM", "中等", "HARD", "困难").getOrDefault(diff, diff);
    }
}
