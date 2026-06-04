package com.exam.controller.student;

import com.exam.common.PageResult;
import com.exam.common.Result;
import com.exam.service.ExamService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 学生成绩控制器
 */
@Api(tags = "学生成绩")
@Validated
@RestController
@RequestMapping("/api/student/scores")
@PreAuthorize("hasRole('STUDENT')")
public class StudentScoreController {

    @Autowired
    private ExamService examService;

    /**
     * 获取我的成绩统计（全部数据）
     */
    @ApiOperation("获取我的成绩统计")
    @GetMapping("/stats")
    public Result<Map<String, Object>> getMyScoreStats(HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");
        Map<String, Object> result = examService.getStudentScoreStats(studentId);
        return Result.success(result);
    }

    /**
     * 获取我的成绩列表
     */
    @ApiOperation("获取我的成绩列表")
    @GetMapping
    public Result<PageResult<Map<String, Object>>> getMyScores(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");
        PageResult<Map<String, Object>> result = examService.getStudentScores(studentId, page, size);
        return Result.success(result);
    }

    /**
     * 获取成绩详情（增加权限校验）
     */
    @ApiOperation("获取成绩详情")
    @GetMapping("/{id}")
    public Result<Map<String, Object>> getScoreDetail(@PathVariable Long id, HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");

        // 先获取考试记录，校验归属
        com.exam.entity.ExamRecord record = examService.getById(id);
        if (record == null) {
            return Result.error("考试记录不存在");
        }
        if (!record.getStudentId().equals(studentId)) {
            return Result.error(403, "无权访问此成绩");
        }

        Map<String, Object> result = examService.getScoreDetail(id);
        return Result.success(result);
    }
}
