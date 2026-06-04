package com.exam.controller.student;

import com.exam.common.PageResult;
import com.exam.common.Result;
import com.exam.service.WrongQuestionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 错题控制器
 */
@Api(tags = "错题管理")
@Validated
@RestController
@RequestMapping("/api/wrong-questions")
@PreAuthorize("hasRole('STUDENT')")
public class WrongQuestionController {

    @Autowired
    private WrongQuestionService wrongQuestionService;

    /**
     * 获取错题列表
     */
    @ApiOperation("获取错题列表")
    @GetMapping
    public Result<PageResult<Map<String, Object>>> getWrongQuestions(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String filterType,
            @RequestParam(required = false) String filterDifficulty,
            HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");
        PageResult<Map<String, Object>> result = wrongQuestionService.getWrongQuestions(
                studentId, page, size, filterType, filterDifficulty);
        return Result.success(result);
    }

    /**
     * 获取错题数量
     */
    @ApiOperation("获取错题数量")
    @GetMapping("/count")
    public Result<Integer> getWrongCount(HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");
        int count = wrongQuestionService.getWrongCount(studentId);
        return Result.success(count);
    }

    /**
     * 删除错题记录（增加归属校验）
     */
    @ApiOperation("删除错题记录")
    @DeleteMapping("/{id}")
    public Result<Void> deleteWrongQuestion(@PathVariable Long id, HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");
        wrongQuestionService.deleteWrongQuestion(id, studentId);
        return Result.success("删除成功", null);
    }
}
