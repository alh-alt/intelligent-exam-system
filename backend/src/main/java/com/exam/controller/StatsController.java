package com.exam.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.exam.common.Result;
import com.exam.entity.*;
import com.exam.service.ExamService;
import com.exam.service.PaperService;
import com.exam.service.QuestionService;
import com.exam.service.UserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 统计排名控制器
 */
@Api(tags = "统计排名")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final ExamService examService;
    private final PaperService paperService;
    private final UserService userService;
    private final QuestionService questionService;

    /**
     * 某试卷的成绩排名
     */
    @GetMapping("/ranking/{paperId}")
    @PreAuthorize("hasAnyRole('TEACHER', 'STUDENT')")
    @ApiOperation("试卷成绩排名")
    public Result<List<Map<String, Object>>> getRanking(@PathVariable Long paperId) {
        LambdaQueryWrapper<ExamRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExamRecord::getPaperId, paperId);
        wrapper.eq(ExamRecord::getStatus, "GRADED");
        wrapper.orderByDesc(ExamRecord::getScore);
        List<ExamRecord> records = examService.list(wrapper);

        List<Map<String, Object>> ranking = new ArrayList<>();
        int rank = 1;
        for (ExamRecord r : records) {
            User student = userService.getById(r.getStudentId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("rank", rank++);
            item.put("studentName", student != null
                    ? (student.getRealName() != null ? student.getRealName() : student.getUsername()) : "-");
            item.put("score", r.getScore());
            item.put("submitTime", r.getSubmitTime());
            ranking.add(item);
        }
        return Result.success(ranking);
    }

    /**
     * 试卷预览（不包含答案）
     */
    @GetMapping("/paper-preview/{paperId}")
    @ApiOperation("试卷预览")
    public Result<Map<String, Object>> previewPaper(@PathVariable Long paperId) {
        Paper paper = paperService.getById(paperId);
        if (paper == null) return Result.error("试卷不存在");

        List<PaperQuestion> pqs = paperService.getPaperQuestions(paperId);
        // 隐藏答案
        List<Map<String, Object>> questions = new ArrayList<>();
        for (PaperQuestion pq : pqs) {
            Question q = questionService.getById(pq.getQuestionId());
            if (q != null) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", q.getId());
                item.put("type", q.getType());
                item.put("content", q.getContent());
                item.put("options", q.getOptions());
                item.put("score", pq.getScore());
                // 不传 answer
                questions.add(item);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("paper", paper);
        result.put("questions", questions);
        return Result.success(result);
    }
}
