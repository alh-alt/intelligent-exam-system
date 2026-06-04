package com.exam.controller.student;

import com.exam.annotation.OperationLog;
import com.exam.common.Result;
import com.exam.entity.ExamRecord;
import com.exam.entity.Paper;
import com.exam.entity.PaperQuestion;
import com.exam.entity.Question;
import com.exam.service.ExamService;
import com.exam.service.PaperService;
import com.exam.service.QuestionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 考试控制器
 */
@Api(tags = "考试管理")
@Validated
@RestController
@RequestMapping("/api/exams")
@PreAuthorize("hasRole('STUDENT')")
public class ExamController {

    @Autowired
    private ExamService examService;

    @Autowired
    private PaperService paperService;

    @Autowired
    private QuestionService questionService;

    /**
     * 获取可参加的考试列表（分页 + 只查已发布）
     */
    @ApiOperation("获取可参加的考试列表")
    @GetMapping("/available")
    public Result<Map<String, Object>> getAvailableExams(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {

        // 只查已发布试卷，包含分页
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Paper> wrapper =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(Paper::getStatus, "PUBLISHED");
        wrapper.orderByDesc(Paper::getCreatedAt);

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<Paper> pageResult =
                paperService.page(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size), wrapper);

        List<Map<String, Object>> list = new ArrayList<>();
        for (Paper paper : pageResult.getRecords()) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", paper.getId());
            map.put("title", paper.getTitle());
            map.put("totalScore", paper.getTotalScore());
            map.put("duration", paper.getDuration());
            list.add(map);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("records", list);
        result.put("total", pageResult.getTotal());
        result.put("pages", pageResult.getPages());
        result.put("current", pageResult.getCurrent());

        return Result.success(result);
    }

    /**
     * 开始考试
     */
    @OperationLog(module = "考试管理", operation = "开始考试")
    @ApiOperation("开始考试")
    @PostMapping("/start")
    public Result<Map<String, Object>> startExam(
            @RequestBody Map<String, Long> body,
            HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");
        Long paperId = body.get("paperId");
        Long courseId = body.get("courseId");

        ExamRecord record = examService.startExam(studentId, paperId, courseId);

        // 获取试卷详情和题目（批量查询避免 N+1）
        Paper paper = paperService.getById(paperId);
        List<PaperQuestion> paperQuestions = paperService.getPaperQuestions(paperId);

        // 批量获取题目
        Set<Long> questionIds = paperQuestions.stream()
                .map(PaperQuestion::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> questionMap = questionIds.isEmpty()
                ? Collections.emptyMap()
                : questionService.listByIds(questionIds).stream()
                    .collect(Collectors.toMap(Question::getId, q -> q));

        List<Map<String, Object>> questions = new ArrayList<>();
        for (PaperQuestion pq : paperQuestions) {
            Question question = questionMap.get(pq.getQuestionId());
            if (question != null) {
                Map<String, Object> map = new HashMap<>();
                map.put("id", question.getId());
                map.put("type", question.getType());
                map.put("difficulty", question.getDifficulty());
                map.put("content", question.getContent());
                map.put("options", question.getOptions());
                map.put("score", pq.getScore());
                questions.add(map);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("examRecordId", record.getId());
        result.put("paper", paper);
        result.put("questions", questions);
        result.put("startTime", record.getStartTime());
        result.put("duration", paper.getDuration());

        return Result.success(result);
    }

    /**
     * 获取考试详情（进行中的考试）
     */
    @ApiOperation("获取考试详情")
    @GetMapping("/{examRecordId}")
    public Result<Map<String, Object>> getExamDetail(
            @PathVariable Long examRecordId,
            HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");

        ExamRecord record = examService.getById(examRecordId);
        if (record == null) {
            return Result.error("考试记录不存在");
        }
        if (!record.getStudentId().equals(studentId)) {
            return Result.error("无权访问");
        }

        Paper paper = paperService.getById(record.getPaperId());
        List<PaperQuestion> paperQuestions = paperService.getPaperQuestions(record.getPaperId());

        // 批量获取题目，避免 N+1
        Set<Long> questionIds = paperQuestions.stream()
                .map(PaperQuestion::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> questionMap = questionIds.isEmpty()
                ? Collections.emptyMap()
                : questionService.listByIds(questionIds).stream()
                    .collect(Collectors.toMap(Question::getId, q -> q));

        List<Map<String, Object>> questions = new ArrayList<>();
        for (PaperQuestion pq : paperQuestions) {
            Question question = questionMap.get(pq.getQuestionId());
            if (question != null) {
                Map<String, Object> map = new HashMap<>();
                map.put("id", question.getId());
                map.put("type", question.getType());
                map.put("difficulty", question.getDifficulty());
                map.put("content", question.getContent());
                map.put("options", question.getOptions());
                map.put("score", pq.getScore());
                questions.add(map);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("paper", paper);
        result.put("questions", questions);
        result.put("startTime", record.getStartTime());
        result.put("duration", paper.getDuration());

        return Result.success(result);
    }

    /**
     * 保存答案
     */
    @ApiOperation("保存答案")
    @PostMapping("/{examRecordId}/answers")
    public Result<Void> saveAnswers(
            @PathVariable Long examRecordId,
            @RequestBody List<Map<String, String>> answers) {
        examService.saveAnswers(examRecordId, answers);
        return Result.success("保存成功", null);
    }

    /**
     * 交卷
     */
    @OperationLog(module = "考试管理", operation = "交卷")
    @ApiOperation("交卷")
    @PostMapping("/{examRecordId}/submit")
    public Result<ExamRecord> submitExam(@PathVariable Long examRecordId) {
        ExamRecord record = examService.submitExam(examRecordId);
        return Result.success("交卷成功", record);
    }

    @ApiOperation("断线重连恢复考试状态")
    @GetMapping("/{examRecordId}/resume")
    public Result<Map<String, Object>> resumeExam(@PathVariable Long examRecordId, HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");
        ExamRecord record = examService.getById(examRecordId);
        if (record == null) return Result.error("考试记录不存在");
        if (!record.getStudentId().equals(studentId)) return Result.error("无权访问");
        if (!"IN_PROGRESS".equals(record.getStatus())) return Result.error("考试已结束");

        Map<String, Object> result = new HashMap<>();
        result.put("examRecordId", record.getId());
        result.put("status", record.getStatus());
        result.put("startTime", record.getStartTime());

        Paper paper = paperService.getById(record.getPaperId());
        result.put("paper", paper);

        // 恢复已保存的答案
        List<com.exam.entity.AnswerRecord> savedAnswers = examService.getAnswerRecords(examRecordId);
        Map<Long, String> answerMap = new HashMap<>();
        for (com.exam.entity.AnswerRecord ar : savedAnswers) {
            answerMap.put(ar.getQuestionId(), ar.getUserAnswer());
        }
        result.put("savedAnswers", answerMap);

        return Result.success(result);
    }
}
