package com.exam.controller.student;

import com.exam.common.Result;
import com.exam.entity.*;
import com.exam.service.*;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 智能助手 — 深度学情分析与个性化学习指导
 *
 * 提供七大核心能力：
 * 1. 智能对话（支持上下文、流式输出和历史记录）
 * 2. 错题深度解析
 * 3. 综合学情报告
 * 4. 单次考试详细分析
 * 5. 知识点掌握度分析
 * 6. AI 辅助出题与组卷
 * 7. 对话历史管理
 */
@Api(tags = "AI学习助手")
@Slf4j
@Validated
@RestController
@RequestMapping("/api/ai")
@PreAuthorize("hasRole('STUDENT')")
public class AIAssistantController {

    @Autowired
    private DeepSeekService deepSeekService;

    @Autowired
    private WrongQuestionService wrongQuestionService;

    @Autowired
    private ExamService examService;

    @Autowired
    private QuestionService questionService;

    @Autowired
    private PaperService paperService;

    @Autowired
    private CourseService courseService;

    @Autowired
    private ConversationService conversationService;

    // ==================== 1. AI 智能对话（升级版） ====================

    @ApiOperation("AI智能对话（支持上下文和历史记录）")
    @PostMapping("/chat")
    @CircuitBreaker(name = "aiChat", fallbackMethod = "chatFallback")
    public Result<Map<String, Object>> chat(
            @RequestBody Map<String, String> req,
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");
        String message = req.get("message");
        String sessionId = req.getOrDefault("sessionId", "default-" + studentId);
        Long conversationId = req.containsKey("conversationId") && !req.get("conversationId").isEmpty()
                ? Long.parseLong(req.get("conversationId")) : null;

        // 如果没有指定对话，自动创建
        if (conversationId == null) {
            String title = message.length() > 30 ? message.substring(0, 30) + "..." : message;
            AiConversation conv = conversationService.createConversation(studentId, title);
            conversationId = conv.getId();
        }

        // 保存用户消息
        conversationService.saveMessage(conversationId, studentId, "user", message);

        List<String> context = buildDetailedStudentContext(studentId);
        String reply;
        try {
            reply = deepSeekService.chat(message,
                    buildChatSystemPrompt(req),
                    context,
                    sessionId);
        } catch (Exception e) {
            reply = "AI 服务暂时繁忙，请稍后再试。\n\n在此期间，您可以：\n• 查看错题本进行针对性复习\n• 回顾历史考试成绩\n• 使用「学情报告」功能查看已有分析";
        }

        // 保存 AI 回复
        conversationService.saveMessage(conversationId, studentId, "assistant", reply);

        Map<String, Object> result = new HashMap<>();
        result.put("reply", reply);
        result.put("sessionId", sessionId);
        result.put("conversationId", conversationId);
        return Result.success(result);
    }

    /** 构建聊天系统提示 */
    private String buildChatSystemPrompt(Map<String, String> req) {
        String mode = req.getOrDefault("mode", "tutor");
        switch (mode) {
            case "exam_analysis":
                return "你是考试分析专家。请对学生的考试数据进行深入分析，找出问题模式和改进方向。回答要基于数据、具体详细。";
            case "study_plan":
                return "你是学习规划师。请根据学生的学习数据，制定个性化的学习计划和复习策略。计划要具体、可执行、有时间节点。";
            case "knowledge_expert":
                return "你是学科知识专家。请针对学生薄弱的知识点进行深入讲解，用通俗易懂的方式帮助理解。配合同类例题效果更好。";
            case "motivator":
                return "你是学习激励导师。请根据学生的进步和努力给予正向鼓励，同时给出真诚的建议。";
            default:
                return "你是全能学习导师。根据学生的实际学习数据，灵活切换角色：分析数据时像分析师，解答疑惑时像老师，制定计划时像规划师，鼓励时像朋友。回答务必详细、个性化、有深度。";
        }
    }

    public Result<Map<String, Object>> chatFallback(
            Map<String, String> req, HttpServletRequest httpRequest, Throwable t) {
        Map<String, Object> result = new HashMap<>();
        result.put("reply", "AI 助手暂时不可用（服务熔断保护中）。\n\n您可以：\n1. 查看错题本针对性复习\n2. 回顾考试分析报告\n3. 使用学习分析页面查看数据趋势\n4. 稍后再试");
        result.put("sessionId", req.getOrDefault("sessionId", ""));
        return Result.success(result);
    }

    // ==================== 1.5 流式对话（SSE） ====================

    @ApiOperation("AI流式对话（SSE）")
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(
            @RequestBody Map<String, String> req,
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");
        String message = req.get("message");
        String sessionId = req.getOrDefault("sessionId", "stream-" + studentId);

        List<String> context = buildDetailedStudentContext(studentId);
        return deepSeekService.chatStream(message,
                buildChatSystemPrompt(req),
                context,
                sessionId);
    }

    // ==================== 2. 错题 AI 深度解析（升级版） ====================

    @ApiOperation("错题AI深度解析")
    @PostMapping("/analyze-wrong")
    @CircuitBreaker(name = "aiChat", fallbackMethod = "analyzeWrongFallback")
    public Result<Map<String, Object>> analyzeWrongQuestion(
            @RequestBody Map<String, Long> req,
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");
        Long wrongQuestionId = req.get("wrongQuestionId");

        WrongQuestion wq = wrongQuestionService.getById(wrongQuestionId);
        if (wq == null || !wq.getStudentId().equals(studentId)) {
            return Result.error("错题记录不存在");
        }

        Question question = questionService.getById(wq.getQuestionId());
        if (question == null) {
            return Result.error("题目不存在");
        }

        // 获取该学生同类错题的统计
        List<WrongQuestion> allWrong = wrongQuestionService.getByStudentId(studentId);
        Set<Long> allWrongQIds = allWrong.stream().map(WrongQuestion::getQuestionId).collect(Collectors.toSet());
        Map<String, Long> typeCount = new HashMap<>();
        for (Long qid : allWrongQIds) {
            Question q = questionService.getById(qid);
            if (q != null) typeCount.merge(q.getType(), 1L, Long::sum);
        }

        String prompt = String.format(
            "请对以下错题进行深度、详细的分析，帮助学生真正理解并避免再犯同类错误。\n\n" +
            "【题目内容】%s\n" +
            "【题型】%s（学生同类错题共 %d 道）\n" +
            "【正确答案】%s\n" +
            "【已有解析】%s\n" +
            "【错误次数】%d 次\n" +
            "【学生全部错题数】%d 道\n\n" +
            "请从以下几个维度进行详细分析（用自然段落，不要用JSON）：\n" +
            "1. 错因诊断：为什么学生会做错？可能的错误思路是什么？\n" +
            "2. 知识点剖析：这道题考查的核心知识点是什么？该知识点在考试中的常见考查方式\n" +
            "3. 解题思路：正确的解题步骤和方法是什么？有什么技巧或口诀？\n" +
            "4. 避坑指南：这类题目常见的陷阱是什么？如何避免？\n" +
            "5. 提升建议：针对这个薄弱点，学生应该如何复习？推荐什么资料或方法？\n" +
            "6. 举一反三：出一道知识点相同但角度不同的练习题（含答案和解析）\n\n" +
            "请以结构化但自然的段落形式输出，每个维度之间用 ### 标题分隔。",
            question.getContent(),
            formatQuestionType(question.getType()),
            typeCount.getOrDefault(question.getType(), 0L),
            question.getAnswer(),
            question.getAnalysis() != null ? question.getAnalysis() : "无",
            wq.getWrongCount(),
            allWrong.size());

        try {
            String aiReply = deepSeekService.chat(prompt,
                    "你是资深教师，擅长发现学生学习中的深层问题。请给出详尽、有深度、个性化的分析。用自然段落+标题结构，不要用JSON。",
                    null, null);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("analysis", aiReply);
            result.put("questionContent", question.getContent());
            result.put("correctAnswer", question.getAnswer());
            result.put("questionType", question.getType());
            result.put("wrongCount", wq.getWrongCount());
            return Result.success(result);
        } catch (Exception e) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("analysis", "### 错因诊断\n请仔细审题，理解题目要求后再作答。\n\n### 提升建议\n建议回顾相关章节内容，加深对基本概念的理解。\n\n### 避坑指南\n遇到类似题目时，注意审题和关键信息提取。");
            fallback.put("questionContent", question.getContent());
            fallback.put("correctAnswer", question.getAnswer());
            fallback.put("questionType", question.getType());
            return Result.success(fallback);
        }
    }

    public Result<Map<String, Object>> analyzeWrongFallback(
            Map<String, Long> req, HttpServletRequest httpRequest, Throwable t) {
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("analysis", "### AI 服务暂时不可用\n\n请查看题目自带的标准解析，或稍后再试 AI 深度解析功能。");
        fallback.put("questionType", "");
        fallback.put("correctAnswer", "");
        return Result.success(fallback);
    }

    // ==================== 3. 综合学情报告（重磅升级） ====================

    @ApiOperation("综合学情分析报告")
    @PostMapping("/learning-report")
    @CircuitBreaker(name = "aiChat", fallbackMethod = "learningReportFallback")
    public Result<Map<String, Object>> learningReport(
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");

        // 收集全方位学习数据
        List<String> context = buildDetailedStudentContext(studentId);

        // 额外收集知识点维度数据
        String knowledgeAnalysis = buildKnowledgeAnalysis(studentId);
        String scoreTrendAnalysis = buildScoreTrendAnalysis(studentId);

        String prompt = String.format(
            "请基于以下完整的学生学习数据，生成一份**深度学情分析报告**。\n\n" +
            "## 学生基础数据\n%s\n\n" +
            "## 知识点掌握度分析\n%s\n\n" +
            "## 成绩趋势\n%s\n\n" +
            "---\n" +
            "请以「学析助手」的身份，撰写一份完整的学情分析报告。报告要深入、个性化、有数据支撑。\n\n" +
            "报告结构（用 Markdown 格式输出）：\n\n" +
            "### 📊 总体评估\n" +
            "（200-300字）基于数据的综合评价，指出整体学习状态、趋势和核心问题。引用具体数字。\n\n" +
            "### 🎯 优势领域\n" +
            "列出2-4个学生表现好的方面（知识点、题型、学习习惯等），每个优势配数据说明。\n\n" +
            "### ⚠️ 薄弱环节\n" +
            "列出2-5个需要重点提升的方面，分析深层原因。按优先级排序。\n\n" +
            "### 📈 成绩趋势分析\n" +
            "分析成绩变化趋势（上升/下降/波动），解读背后的原因，预测如果不改进的下次考试表现。\n\n" +
            "### 🔍 错题模式诊断\n" +
            "从错题中找出规律：是概念不清、审题失误、计算错误还是知识点盲区？分析集中出错的题型和知识点。\n\n" +
            "### 📋 个性化提升方案\n" +
            "给出3-5条具体、可执行的提升建议，每条包含：目标、方法、预期效果、建议时间分配。\n\n" +
            "### 🎯 下阶段重点\n" +
            "明确下一步优先做什么（按周给出计划），包含具体的学习任务和里程碑。\n\n" +
            "### 💪 鼓励寄语\n" +
            "一段真诚的鼓励话，肯定学生的努力和进步，激发学习动力。\n\n" +
            "注意：报告要像一位经验丰富的导师手写的那样，有人情味、有深度、有见地。",
            String.join("\n", context.stream().map(s -> "- " + s).collect(Collectors.toList())),
            knowledgeAnalysis,
            scoreTrendAnalysis);

        try {
            String aiReply = deepSeekService.chat(prompt,
                    "你是资深学习分析师和教育专家，拥有20年教学经验。请基于数据给出深入、真诚、个性化的学情分析。用Markdown格式，避免套话。",
                    null, null);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("report", aiReply);
            result.put("generatedAt", new Date());
            result.put("dataVersion", "v2.0");
            return Result.success(result);
        } catch (Exception e) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("report", "### 📊 总体评估\nAI 服务暂时不可用，无法生成详细分析。以下是基于数据的简要总结。\n\n" +
                String.join("\n", context.stream().map(s -> "- " + s).collect(Collectors.toList())) +
                "\n\n请稍后再试获取完整 AI 分析报告。");
            fallback.put("generatedAt", new Date());
            return Result.success(fallback);
        }
    }

    public Result<Map<String, Object>> learningReportFallback(
            HttpServletRequest httpRequest, Throwable t) {
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("report", "### AI 服务暂时不可用\n\n请稍后再试。您可以先查看「学习分析」页面了解数据趋势。");
        return Result.success(fallback);
    }

    // ==================== 4. 单次考试深度分析（NEW） ====================

    @ApiOperation("单次考试深度分析")
    @PostMapping("/exam-analysis/{examId}")
    @CircuitBreaker(name = "aiChat", fallbackMethod = "examAnalysisFallback")
    public Result<Map<String, Object>> analyzeExam(
            @PathVariable Long examId,
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");

        // 获取考试详情
        Map<String, Object> scoreDetail = examService.getScoreDetail(examId);
        if (scoreDetail == null) {
            return Result.error("考试记录不存在");
        }

        ExamRecord record = (ExamRecord) scoreDetail.get("examRecord");
        if (!record.getStudentId().equals(studentId)) {
            return Result.error("无权查看此考试记录");
        }

        Paper paper = (Paper) scoreDetail.get("paper");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> answerRecords = (List<Map<String, Object>>) scoreDetail.get("answerRecords");

        // 构建考试详细数据
        StringBuilder examData = new StringBuilder();
        examData.append(String.format("试卷：%s（总分 %.0f 分，时长 %d 分钟）\n",
                paper != null ? paper.getTitle() : "未知",
                paper != null ? paper.getTotalScore() : 0,
                paper != null ? paper.getDuration() : 0));
        examData.append(String.format("得分：%.1f 分", record.getScore() != null ? record.getScore() : 0));
        if (paper != null && paper.getTotalScore() != null && paper.getTotalScore() > 0) {
            double rate = record.getScore() / paper.getTotalScore() * 100;
            examData.append(String.format("（得分率 %.1f%%）", rate));
        }
        examData.append("\n\n各题答题情况：\n");

        // 分类统计
        int correctCount = 0, wrongCount = 0;
        Map<String, List<Map<String, Object>>> byType = new LinkedHashMap<>();
        for (Map<String, Object> ar : answerRecords) {
            Integer isCorrect = (Integer) ar.get("isCorrect");
            if (isCorrect != null && isCorrect == 1) correctCount++;
            else wrongCount++;

            String type = (String) ar.get("type");
            if (type != null) {
                byType.computeIfAbsent(type, k -> new ArrayList<>()).add(ar);
            }
        }
        examData.append(String.format("正确 %d 题 / 错误 %d 题（共 %d 题）\n", correctCount, wrongCount, answerRecords.size()));

        // 按题型统计
        for (Map.Entry<String, List<Map<String, Object>>> entry : byType.entrySet()) {
            long typeCorrect = entry.getValue().stream().filter(ar -> {
                Integer ic = (Integer) ar.get("isCorrect");
                return ic != null && ic == 1;
            }).count();
            examData.append(String.format("%s：%d/%d 正确\n",
                    formatQuestionType(entry.getKey()), typeCorrect, entry.getValue().size()));
        }

        // 错题详情
        examData.append("\n错题详情：\n");
        for (Map<String, Object> ar : answerRecords) {
            Integer isCorrect = (Integer) ar.get("isCorrect");
            if (isCorrect == null || isCorrect != 1) {
                examData.append(String.format("- [%s] %s\n  正确答案：%s | 你的答案：%s\n",
                        formatQuestionType((String) ar.get("type")),
                        ar.get("content"),
                        ar.get("correctAnswer"),
                        ar.get("userAnswer") != null ? ar.get("userAnswer") : "未作答"));
            }
        }

        String prompt = String.format(
            "请对以下考试进行深度分析：\n\n%s\n\n" +
            "请从以下角度进行全面分析（用 Markdown 格式，详细展开）：\n\n" +
            "### 📊 考试概况\n" +
            "整体评价这次考试表现，与学生的平均水平对比。\n\n" +
            "### ✅ 表现好的方面\n" +
            "哪些题型/知识点掌握得好，为什么？\n\n" +
            "### ⚠️ 失分分析\n" +
            "逐题分析失分原因：知识盲区、审题不清、粗心、时间不够、计算错误等。找出失分模式。\n\n" +
            "### 📈 与历史对比\n" +
            "结合学生的历史数据，这次考试反映出的进步或退步。\n\n" +
            "### 🎯 针对性提升方案\n" +
            "基于这次暴露的问题，给出具体提升建议。每个建议包含：针对什么问题 → 具体方法 → 预期效果。\n\n" +
            "### 💡 下次考试策略\n" +
            "时间分配建议、答题顺序建议、检查策略等。",
            examData.toString());

        try {
            String aiReply = deepSeekService.chat(prompt,
                    "你是考试分析专家。请对学生的单次考试进行全面、深入的诊断分析。用Markdown格式输出，分析要有深度，建议要具体可行。",
                    buildDetailedStudentContext(studentId), null);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("analysis", aiReply);
            result.put("examId", examId);
            result.put("score", record.getScore());
            result.put("paperTitle", paper != null ? paper.getTitle() : "");
            result.put("totalScore", paper != null ? paper.getTotalScore() : 0);
            result.put("correctCount", correctCount);
            result.put("wrongCount", wrongCount);
            return Result.success(result);
        } catch (Exception e) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("analysis", "### AI 服务暂时不可用\n\n请稍后再试。您可以先查看各题的正确答案和解析。");
            return Result.success(fallback);
        }
    }

    public Result<Map<String, Object>> examAnalysisFallback(
            Long examId, HttpServletRequest httpRequest, Throwable t) {
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("analysis", "### AI 考试分析服务不可用\n\n请稍后再试。");
        return Result.success(fallback);
    }

    // ==================== 5. 知识点掌握度分析（NEW） ====================

    @ApiOperation("知识点掌握度分析")
    @PostMapping("/knowledge-analysis")
    @CircuitBreaker(name = "aiChat", fallbackMethod = "knowledgeAnalysisFallback")
    public Result<Map<String, Object>> knowledgeAnalysis(
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");

        String knowledgeData = buildKnowledgeAnalysis(studentId);
        List<String> context = buildDetailedStudentContext(studentId);

        String prompt = String.format(
            "请基于学生的知识点掌握情况，进行深度分析：\n\n%s\n\n" +
            "请按以下结构输出详细分析（Markdown 格式）：\n\n" +
            "### 🗺️ 知识图谱诊断\n" +
            "分析学生在各知识点上的掌握情况，识别知识体系的强项和缺口。\n\n" +
            "### 🔴 高危知识点\n" +
            "列出错题最集中的前3-5个知识点，分析为什么难以掌握，对后续学习的影响。\n\n" +
            "### 🟡 需巩固知识点\n" +
            "列出掌握不够牢固的知识点，给出巩固建议。\n\n" +
            "### 🟢 已掌握知识点\n" +
            "列出掌握较好的知识点，鼓励在此基础上拓展。\n\n" +
            "### 🔗 知识关联分析\n" +
            "分析知识点之间的依赖关系，指出哪些基础知识点需要先补上，才能学好后续内容。\n\n" +
            "### 📖 推荐学习路径\n" +
            "给出推荐的知识点学习顺序和优先级，形成清晰的学习路线图。\n\n" +
            "### 🛠️ 配套资源推荐\n" +
            "针对薄弱知识点推荐学习资源类型（教材章节、视频教程、练习题集等）。",
            knowledgeData);

        try {
            String aiReply = deepSeekService.chat(prompt,
                    "你是学科知识体系专家。请基于学生的错题和考试数据，分析知识点掌握情况，给出系统化的学习路径建议。",
                    context, null);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("analysis", aiReply);
            result.put("generatedAt", new Date());
            return Result.success(result);
        } catch (Exception e) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("analysis", "### AI 知识分析服务不可用\n\n请稍后再试。");
            return Result.success(fallback);
        }
    }

    public Result<Map<String, Object>> knowledgeAnalysisFallback(
            HttpServletRequest httpRequest, Throwable t) {
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("analysis", "### AI 知识分析服务暂不可用\n\n请稍后重试。");
        return Result.success(fallback);
    }

    // ==================== 6. AI 辅助出题（升级版） ====================

    @ApiOperation("AI生成题目")
    @PostMapping("/generate-question")
    @PreAuthorize("hasAnyRole('TEACHER', 'STUDENT')")
    @CircuitBreaker(name = "aiChat", fallbackMethod = "generateQuestionFallback")
    public Result<Map<String, Object>> generateQuestion(
            @RequestBody Map<String, String> req) {
        String topic = req.getOrDefault("topic", "基础知识");
        String type = req.getOrDefault("type", "SINGLE");
        String difficulty = req.getOrDefault("difficulty", "MEDIUM");

        String typeDesc = Map.of(
            "SINGLE", "单选题（4个选项，只有一个正确答案）",
            "MULTIPLE", "多选题（4个选项，多个正确答案）",
            "JUDGE", "判断题（正确或错误）",
            "FILL", "填空题",
            "SHORT_ANSWER", "简答题"
        ).getOrDefault(type, "单选题");

        String prompt = String.format(
            "请生成一道高质量的考试题目，要求：内容严谨、选项有迷惑性、解析详尽。\n\n" +
            "【主题/知识点】%s\n" +
            "【题型】%s\n" +
            "【难度】%s\n\n" +
            "请按以下 JSON 格式返回（不要包含其他文字）：\n" +
            "{\"content\": \"题目内容（完整表述）\", " +
            "\"options\": [\"A. 选项1\", \"B. 选项2\", \"C. 选项3\", \"D. 选项4\"], " +
            "\"answer\": \"A\", " +
            "\"analysis\": \"详细解析（包含每个选项的分析、解题思路、易错点提醒）\", " +
            "\"knowledgePoint\": \"考查的知识点（精确命名）\"}\n\n" +
            "注意：判断题options为[\"正确\", \"错误\"]，填空/简答题options为空数组。解析要详细，至少100字。",
            topic, typeDesc, difficulty);

        try {
            String aiReply = deepSeekService.chat(prompt, "你是资深出题专家。请出高质量、有区分度的考试题。解析要详尽。", null, null);
            Map<String, Object> question = parseAIJson(aiReply);
            question.put("type", type);
            question.put("difficulty", difficulty);
            return Result.success(question);
        } catch (Exception e) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("content", "AI 出题服务暂时不可用，请手动录入题目。");
            return Result.success(fallback);
        }
    }

    public Result<Map<String, Object>> generateQuestionFallback(
            Map<String, String> req, Throwable t) {
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("content", "AI 出题服务暂时不可用。");
        return Result.success(fallback);
    }

    // ==================== 6.5 批量AI出题（一键扩充题库） ====================

    @ApiOperation("批量AI出题 — 输入课程名称，一键生成多道题目")
    @PostMapping("/batch-generate-questions")
    @PreAuthorize("hasAnyRole('TEACHER', 'STUDENT')")
    public Result<Map<String, Object>> batchGenerateQuestions(
            @RequestBody Map<String, String> req,
            HttpServletRequest httpRequest) {
        Long creatorId = (Long) httpRequest.getAttribute("userId");
        String courseName = req.getOrDefault("courseName", "").trim();
        if (courseName.isEmpty()) {
            return Result.error("请输入课程/主题名称");
        }

        int count = parseIntOrDefault(req.get("count"), 10);
        count = Math.min(count, 30); // 限制一次最多30道

        // 定义题型和难度配比：生成一套完整的题目组合
        // 单选题 40%，多选题 15%，判断题 25%，简答题 20%
        int singleCount = Math.max(1, count * 40 / 100);
        int multiCount = Math.max(1, count * 15 / 100);
        int judgeCount = Math.max(1, count * 25 / 100);
        int shortCount = Math.max(0, count - singleCount - multiCount - judgeCount);

        String[] difficulties = {"EASY", "MEDIUM", "HARD"};
        String[] diffRatio = {"EASY", "EASY", "MEDIUM", "MEDIUM", "MEDIUM", "HARD", "HARD"}; // ~3:3:2

        String promptTemplate = "请生成一道高质量的考试题目，主题围绕「%s」。\n\n" +
            "【题型】%s\n" +
            "【难度】%s\n\n" +
            "要求：\n" +
            "- 题目内容与主题紧密相关，有实际考查意义\n" +
            "- 题目表述清晰、严谨，无歧义\n" +
            "- 答案必须准确无误\n" +
            "- 解析要详细，说明解题思路和易错点\n\n" +
            "请用 JSON 格式返回（不要包含其他文字）：\n" +
            "{\"content\": \"题目内容\", " +
            "\"options\": [\"A. xx\", \"B. xx\", \"C. xx\", \"D. xx\"], " +
            "\"answer\": \"正确答案\", " +
            "\"analysis\": \"详细解析（至少50字）\", " +
            "\"knowledgePoint\": \"考查知识点\"}\n\n" +
            "注意：判断题options为[\"正确\", \"错误\"]，填空/简答题options为空数组[]。";

        int successCount = 0;
        int failCount = 0;
        List<Map<String, Object>> generatedQuestions = new ArrayList<>();

        // 生成各类题型
        successCount += generateQuestionsOfType(courseName, "SINGLE", singleCount,
                diffRatio, promptTemplate, creatorId, generatedQuestions);
        successCount += generateQuestionsOfType(courseName, "MULTIPLE", multiCount,
                diffRatio, promptTemplate, creatorId, generatedQuestions);
        successCount += generateQuestionsOfType(courseName, "JUDGE", judgeCount,
                diffRatio, promptTemplate, creatorId, generatedQuestions);
        if (shortCount > 0) {
            successCount += generateQuestionsOfType(courseName, "SHORT_ANSWER", shortCount,
                    diffRatio, promptTemplate, creatorId, generatedQuestions);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("courseName", courseName);
        result.put("totalRequested", count);
        result.put("successCount", successCount);
        result.put("failCount", failCount);
        result.put("generatedQuestions", generatedQuestions);
        return Result.success(
                String.format("成功生成 %d 道题目" + (failCount > 0 ? "，%d 道失败" : ""),
                        successCount, failCount),
                result);
    }

    /** 批量生成指定题型的题目并保存到数据库 */
    private int generateQuestionsOfType(String courseName, String type, int count,
                                         String[] diffRatio, String promptTemplate,
                                         Long creatorId, List<Map<String, Object>> resultList) {
        int success = 0;
        String typeName = formatQuestionType(type);

        for (int i = 0; i < count; i++) {
            String difficulty = diffRatio[i % diffRatio.length];

            String prompt = String.format(promptTemplate, courseName,
                    typeName + "（" + formatDifficulty(difficulty) + "难度）",
                    difficulty);

            try {
                String aiReply = deepSeekService.chat(prompt,
                        "你是资深出题专家。只返回JSON，不要多余内容。题目要有实际考查价值。",
                        null, null);
                Map<String, Object> qData = parseAIJson(aiReply);

                // 保存到数据库
                Question question = new Question();
                question.setType(type);
                question.setDifficulty(difficulty);
                question.setContent((String) qData.getOrDefault("content", ""));
                question.setAnswer((String) qData.getOrDefault("answer", ""));
                question.setAnalysis((String) qData.getOrDefault("analysis", ""));

                @SuppressWarnings("unchecked")
                List<String> options = (List<String>) qData.get("options");
                if (options != null && !options.isEmpty()) {
                    question.setOptions(options);
                } else if ("JUDGE".equals(type)) {
                    question.setOptions(List.of("正确", "错误"));
                }

                // 根据难度设置分值
                double score = "EASY".equals(difficulty) ? 2 : ("MEDIUM".equals(difficulty) ? 5 : 8);
                question.setScore(score);
                question.setCreatorId(creatorId);

                questionService.save(question);

                // 构建返回数据
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", question.getId());
                item.put("type", type);
                item.put("difficulty", difficulty);
                item.put("content", question.getContent());
                item.put("answer", question.getAnswer());
                item.put("score", score);
                resultList.add(item);

                success++;
                log.info("AI 批量出题成功: [{}/{}] {} - {}", type, difficulty,
                        question.getContent().length() > 30
                                ? question.getContent().substring(0, 30) + "..."
                                : question.getContent());

            } catch (Exception e) {
                log.error("AI 批量出题失败: [{}/{}] 第{}道", type, difficulty, i + 1, e);
            }

            // 每道题之间短暂延迟，避免API限流
            if (i < count - 1) {
                try { Thread.sleep(50); } catch (InterruptedException ignored) {}
            }
        }

        return success;
    }

    private int parseIntOrDefault(String val, int defaultVal) {
        if (val == null || val.isEmpty()) return defaultVal;
        try { return Integer.parseInt(val); } catch (NumberFormatException e) { return defaultVal; }
    }

    // ==================== 7. 智能组卷建议（升级版） ====================

    @ApiOperation("AI智能组卷建议")
    @PostMapping("/paper-plan")
    @PreAuthorize("hasAnyRole('TEACHER', 'STUDENT')")
    @CircuitBreaker(name = "aiChat", fallbackMethod = "paperPlanFallback")
    public Result<Map<String, Object>> paperPlan(
            @RequestBody Map<String, String> req) {
        String subject = req.getOrDefault("subject", "综合测试");
        String duration = req.getOrDefault("duration", "120");
        String totalScore = req.getOrDefault("totalScore", "100");

        String prompt = String.format(
            "请为以下考试设计科学合理的组卷方案：\n" +
            "【考试主题】%s\n" +
            "【考试时长】%s 分钟\n" +
            "【总分】%s 分\n\n" +
            "请按以下 JSON 格式返回方案（不要包含其他文字）：\n" +
            "{\"planName\": \"方案名称\", " +
            "\"sections\": [" +
            "  {\"type\": \"SINGLE\", \"count\": 10, \"scorePerQuestion\": 2, \"difficulty\": \"EASY5/MEDIUM3/HARD2\"}," +
            "  {\"type\": \"MULTIPLE\", \"count\": 5, \"scorePerQuestion\": 4, \"difficulty\": \"MEDIUM3/HARD2\"}," +
            "  {\"type\": \"JUDGE\", \"count\": 10, \"scorePerQuestion\": 1, \"difficulty\": \"EASY6/MEDIUM4\"}," +
            "  {\"type\": \"FILL\", \"count\": 5, \"scorePerQuestion\": 3, \"difficulty\": \"MEDIUM3/HARD2\"}," +
            "  {\"type\": \"SHORT_ANSWER\", \"count\": 2, \"scorePerQuestion\": 10, \"difficulty\": \"MEDIUM1/HARD1\"}" +
            "], " +
            "\"totalQuestions\": 总题数, " +
            "\"totalScore\": 总分(需等于各section分数之和), " +
            "\"advice\": \"组卷建议(200字内，说明难度梯度、时间分配、覆盖的知识点范围)\"}\n\n" +
            "要求：1. 难度比例合理（基础:中等:困难 ≈ 5:3:2 或根据实际情况调整）2. 各题型分数总和等于总分 3. 留有合理的答题时间",
            subject, duration, totalScore);

        try {
            String aiReply = deepSeekService.chat(prompt,
                    "你是资深教育测量专家，擅长设计科学合理的考试方案。请根据考试目标给出最优的组卷方案。",
                    null, null);
            Map<String, Object> plan = parseAIJson(aiReply);
            return Result.success(plan);
        } catch (Exception e) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("planName", "默认组卷方案");
            fallback.put("advice", "AI 组卷服务暂时不可用。建议按照基础:中等:困难=5:3:2的比例手动组卷。");
            return Result.success(fallback);
        }
    }

    public Result<Map<String, Object>> paperPlanFallback(
            Map<String, String> req, Throwable t) {
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("planName", "AI 组卷服务暂时不可用");
        return Result.success(fallback);
    }

    // ==================== 8. 对话历史管理 ====================

    @ApiOperation("获取对话列表")
    @GetMapping("/conversations")
    public Result<List<Map<String, Object>>> listConversations(HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");
        return Result.success(conversationService.listConversations(studentId));
    }

    @ApiOperation("获取对话消息")
    @GetMapping("/conversations/{id}")
    public Result<Map<String, Object>> getConversation(
            @PathVariable Long id,
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");
        List<AiMessage> messages = conversationService.getMessages(id, studentId);

        // 同时获取对话信息
        AiConversation conv = conversationService.getById(id);
        if (conv != null && !conv.getStudentId().equals(studentId)) {
            return Result.error("无权查看此对话");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("conversationId", id);
        result.put("title", conv != null ? conv.getTitle() : "");
        result.put("messages", messages);
        return Result.success(result);
    }

    @ApiOperation("创建新对话")
    @PostMapping("/conversations")
    public Result<Map<String, Object>> createConversation(
            @RequestBody Map<String, String> req,
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");
        String title = req.getOrDefault("title", "新对话");
        AiConversation conv = conversationService.createConversation(studentId, title);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", conv.getId());
        result.put("title", conv.getTitle());
        result.put("createdAt", conv.getCreatedAt());
        return Result.success(result);
    }

    @ApiOperation("更新对话标题")
    @PutMapping("/conversations/{id}/title")
    public Result<String> updateConversationTitle(
            @PathVariable Long id,
            @RequestBody Map<String, String> req,
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");
        String title = req.get("title");
        if (title == null || title.trim().isEmpty()) {
            return Result.error("标题不能为空");
        }
        conversationService.updateTitle(id, studentId, title);
        return Result.success("标题已更新");
    }

    @ApiOperation("删除对话")
    @DeleteMapping("/conversations/{id}")
    public Result<String> deleteConversation(
            @PathVariable Long id,
            HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");
        conversationService.deleteConversation(id, studentId);
        return Result.success("对话已删除");
    }

    @ApiOperation("清除内存对话上下文")
    @PostMapping("/clear-history")
    public Result<String> clearHistory(@RequestBody Map<String, String> req,
                                       HttpServletRequest httpRequest) {
        Long studentId = (Long) httpRequest.getAttribute("userId");
        String sessionId = req.getOrDefault("sessionId", "default-" + studentId);
        deepSeekService.clearSession(sessionId);
        return Result.success("AI 上下文已清除");
    }

    // ==================== 辅助方法 ====================

    /** 构建详细的学生学习上下文 */
    private List<String> buildDetailedStudentContext(Long studentId) {
        List<String> context = new ArrayList<>();

        // 1. 错题统计
        List<WrongQuestion> wqs = wrongQuestionService.getByStudentId(studentId);
        context.add("错题总数：" + wqs.size() + " 道");

        if (!wqs.isEmpty()) {
            // 按题型统计
            Set<Long> qIds = wqs.stream().map(WrongQuestion::getQuestionId).collect(Collectors.toSet());
            Map<String, Long> typeCount = new LinkedHashMap<>();
            Map<String, Long> difficultyCount = new LinkedHashMap<>();
            Set<String> knowledgePoints = new LinkedHashSet<>();
            for (Long qid : qIds) {
                Question q = questionService.getById(qid);
                if (q != null) {
                    typeCount.merge(formatQuestionType(q.getType()), 1L, Long::sum);
                    difficultyCount.merge(formatDifficulty(q.getDifficulty()), 1L, Long::sum);
                    if (q.getAnalysis() != null && !q.getAnalysis().isEmpty()) {
                        // 从解析中尝试提取知识点（简单方式）
                        String analysis = q.getAnalysis();
                        if (analysis.length() > 3) {
                            knowledgePoints.add(analysis.substring(0, Math.min(20, analysis.length())));
                        }
                    }
                }
            }
            context.add("错题题型分布：" + typeCount);
            context.add("错题难度分布：" + difficultyCount);

            // 高频错题（错3次以上）
            List<WrongQuestion> highFreq = wqs.stream()
                    .filter(w -> w.getWrongCount() >= 3)
                    .collect(Collectors.toList());
            if (!highFreq.isEmpty()) {
                StringBuilder hfInfo = new StringBuilder("高频错题（≥3次）：");
                for (WrongQuestion wq : highFreq) {
                    Question q = questionService.getById(wq.getQuestionId());
                    if (q != null) {
                        hfInfo.append(String.format("\n  - [%s] %s（错%d次）",
                                formatQuestionType(q.getType()),
                                q.getContent().length() > 30 ? q.getContent().substring(0, 30) + "..." : q.getContent(),
                                wq.getWrongCount()));
                    }
                }
                context.add(hfInfo.toString());
            }
        }

        // 2. 成绩统计
        var scoresRes = examService.getStudentScores(studentId, 1, 50);
        if (scoresRes.getTotal() > 0) {
            List<Map<String, Object>> allScores = new ArrayList<>();
            // 获取所有成绩数据
            var allScoresRes = examService.getStudentScores(studentId, 1, (int) Math.min(scoresRes.getTotal(), 100));
            allScores = allScoresRes.getRecords();

            double avgScore = allScores.stream()
                    .mapToDouble(r -> {
                        Object s = r.get("score");
                        return s instanceof Number ? ((Number) s).doubleValue() : 0;
                    }).average().orElse(0);
            double maxScore = allScores.stream()
                    .mapToDouble(r -> {
                        Object s = r.get("score");
                        return s instanceof Number ? ((Number) s).doubleValue() : 0;
                    }).max().orElse(0);
            double minScore = allScores.stream()
                    .mapToDouble(r -> {
                        Object s = r.get("score");
                        return s instanceof Number ? ((Number) s).doubleValue() : 0;
                    }).min().orElse(0);

            context.add(String.format("已完成考试：%d 次", allScores.size()));
            context.add(String.format("平均分：%.1f 分", Math.round(avgScore * 10) / 10.0));
            context.add(String.format("最高分：%.1f 分 / 最低分：%.1f 分", maxScore, minScore));

            // 最近5次成绩趋势
            if (allScores.size() >= 2) {
                StringBuilder trend = new StringBuilder("最近成绩趋势：");
                List<Map<String, Object>> recent = allScores.subList(0, Math.min(5, allScores.size()));
                for (Map<String, Object> r : recent) {
                    Object s = r.get("score");
                    Object title = r.get("paperTitle");
                    double score = s instanceof Number ? ((Number) s).doubleValue() : 0;
                    trend.append(String.format("\n  - %s：%.1f 分", title != null ? title : "未知", score));
                }
                context.add(trend.toString());

                // 趋势判断
                if (recent.size() >= 2) {
                    double first = ((Number) recent.get(recent.size() - 1).get("score")).doubleValue();
                    double last = ((Number) recent.get(0).get("score")).doubleValue();
                    String trendDir = last > first ? "↑ 上升" : (last < first ? "↓ 下降" : "→ 平稳");
                    context.add("成绩趋势：" + trendDir);
                }
            }
        }

        // 3. 课程信息
        List<CourseEnrollment> enrollments = courseService.getStudentEnrollments(studentId);
        if (!enrollments.isEmpty()) {
            context.add("选修课程数：" + enrollments.size() + " 门");
        }

        return context;
    }

    /** 构建知识点分析数据 */
    private String buildKnowledgeAnalysis(Long studentId) {
        StringBuilder sb = new StringBuilder();
        List<WrongQuestion> wqs = wrongQuestionService.getByStudentId(studentId);

        if (wqs.isEmpty()) {
            sb.append("暂无错题数据，无法进行知识点分析。");
            return sb.toString();
        }

        // 按题型统计正确率
        Set<Long> allQIds = wqs.stream().map(WrongQuestion::getQuestionId).collect(Collectors.toSet());
        Map<String, List<Question>> questionsByType = new LinkedHashMap<>();
        for (Long qid : allQIds) {
            Question q = questionService.getById(qid);
            if (q != null) {
                questionsByType.computeIfAbsent(q.getType(), k -> new ArrayList<>()).add(q);
            }
        }

        sb.append("错题涉及的知识领域：\n");
        for (Map.Entry<String, List<Question>> entry : questionsByType.entrySet()) {
            sb.append(String.format("\n%s（%d 道错题）：\n", formatQuestionType(entry.getKey()), entry.getValue().size()));
            for (Question q : entry.getValue()) {
                String content = q.getContent().length() > 50 ? q.getContent().substring(0, 50) + "..." : q.getContent();
                sb.append(String.format("  - %s [难度:%s]\n", content, formatDifficulty(q.getDifficulty())));
            }
        }

        // 考试中的知识点表现
        var scoresRes = examService.getStudentScores(studentId, 1, 10);
        if (scoresRes.getTotal() > 0) {
            sb.append("\n近期考试成绩：\n");
            for (Map<String, Object> r : scoresRes.getRecords()) {
                Object s = r.get("score");
                Object title = r.get("paperTitle");
                Object total = r.get("totalScore");
                double score = s instanceof Number ? ((Number) s).doubleValue() : 0;
                double totalScore = total instanceof Number ? ((Number) total).doubleValue() : 100;
                double rate = totalScore > 0 ? score / totalScore * 100 : 0;
                sb.append(String.format("  - %s：%.1f/%.0f (%.1f%%)\n",
                        title != null ? title : "未知", score, totalScore, rate));
            }
        }

        return sb.toString();
    }

    /** 构建成绩趋势分析 */
    private String buildScoreTrendAnalysis(Long studentId) {
        StringBuilder sb = new StringBuilder();
        var scoresRes = examService.getStudentScores(studentId, 1, 50);
        if (scoresRes.getTotal() == 0) {
            sb.append("暂无考试成绩数据。");
            return sb.toString();
        }

        List<Map<String, Object>> scores = scoresRes.getRecords();
        sb.append(String.format("共 %d 次考试。\n", scores.size()));

        // 按时间排序并展示趋势
        List<Map<String, Object>> sorted = new ArrayList<>(scores);
        sorted.sort(Comparator.comparing(r -> {
            Object t = r.get("submitTime");
            return t != null ? t.toString() : "";
        }));

        sb.append("\n成绩变化（按时间顺序）：\n");
        double prevScore = -1;
        for (int i = 0; i < sorted.size(); i++) {
            Map<String, Object> r = sorted.get(i);
            Object s = r.get("score");
            Object title = r.get("paperTitle");
            double score = s instanceof Number ? ((Number) s).doubleValue() : 0;
            String arrow = "";
            if (prevScore >= 0) {
                arrow = score > prevScore ? " ↑" : (score < prevScore ? " ↓" : " →");
            }
            sb.append(String.format("  第%d次 - %s：%.1f 分%s\n",
                    i + 1, title != null ? title : "未知", score, arrow));
            prevScore = score;
        }

        // 计算波动
        if (sorted.size() >= 2) {
            double first = ((Number) sorted.get(0).get("score")).doubleValue();
            double last = ((Number) sorted.get(sorted.size() - 1).get("score")).doubleValue();
            sb.append(String.format("\n首次成绩：%.1f → 最近成绩：%.1f", first, last));
            if (last > first) sb.append("（总体进步）");
            else if (last < first) sb.append("（总体退步，需要关注）");
            else sb.append("（保持不变，需要突破瓶颈）");
        }

        return sb.toString();
    }

    /** 从 AI 返回中解析 JSON */
    private Map<String, Object> parseAIJson(String aiReply) {
        if (aiReply == null || aiReply.isEmpty()) return new LinkedHashMap<>();
        try {
            String json = DeepSeekService.extractJson(aiReply);
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return mapper.readValue(json, Map.class);
        } catch (Exception e) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("raw", aiReply);
            return fallback;
        }
    }

    private String formatQuestionType(String type) {
        return Map.of(
            "SINGLE", "单选题",
            "MULTIPLE", "多选题",
            "JUDGE", "判断题",
            "FILL", "填空题",
            "SHORT_ANSWER", "简答题"
        ).getOrDefault(type, type);
    }

    private String formatDifficulty(String difficulty) {
        return Map.of(
            "EASY", "简单",
            "MEDIUM", "中等",
            "HARD", "困难"
        ).getOrDefault(difficulty, difficulty);
    }
}
