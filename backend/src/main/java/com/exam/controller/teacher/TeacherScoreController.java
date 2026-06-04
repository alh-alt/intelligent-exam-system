package com.exam.controller.teacher;

import com.exam.common.PageResult;
import com.exam.common.Result;
import com.exam.entity.ExamRecord;
import com.exam.service.ExamService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 教师端成绩管理控制器
 */
@Api(tags = "教师端成绩管理")
@Validated
@RestController
@RequestMapping("/api/scores")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherScoreController {

    @Autowired
    private ExamService examService;

    /**
     * 获取成绩列表（教师端）
     */
    @ApiOperation("获取成绩列表")
    @GetMapping
    public Result<PageResult<Map<String, Object>>> getScores(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long paperId,
            @RequestParam(required = false) String status) {
        PageResult<Map<String, Object>> result = examService.getTeacherScores(page, size, paperId, keyword, status);
        return Result.success(result);
    }

    /**
     * 获取成绩详情
     */
    @ApiOperation("获取成绩详情")
    @GetMapping("/{id}")
    public Result<Map<String, Object>> getScoreDetail(@PathVariable Long id) {
        Map<String, Object> result = examService.getScoreDetail(id);
        return Result.success(result);
    }

    /**
     * 成绩统计（全部数据，不受分页影响）
     */
    @ApiOperation("成绩统计")
    @GetMapping("/stats")
    public Result<Map<String, Object>> getScoreStats(
            @RequestParam(required = false) Long paperId) {
        Map<String, Object> result = examService.getTeacherScoreStats(paperId);
        return Result.success(result);
    }

    /**
     * AI 辅助批改（返回建议分数和评语）
     */
    @ApiOperation("AI辅助批改")
    @PostMapping("/{id}/ai-grade")
    public Result<List<Map<String, Object>>> aiGrade(@PathVariable Long id) {
        List<Map<String, Object>> result = examService.aiGradeExam(id);
        return Result.success("AI 评分建议已生成", result);
    }

    /**
     * 批改试卷
     */
    @ApiOperation("批改试卷")
    @PostMapping("/{id}/grade")
    public Result<Void> gradeExam(
            @PathVariable Long id,
            @RequestBody List<Map<String, Object>> grades) {
        examService.gradeExam(id, grades);
        return Result.success("批改成功", null);
    }
}
