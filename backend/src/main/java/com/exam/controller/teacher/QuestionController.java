package com.exam.controller.teacher;

import com.exam.annotation.OperationLog;
import com.exam.common.PageResult;
import com.exam.common.Result;
import com.exam.dto.QuestionDTO;
import com.exam.entity.Question;
import com.exam.service.QuestionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 题目管理控制器
 */
@Api(tags = "题库管理")
@Validated
@RestController
@RequestMapping("/api/questions")
@PreAuthorize("hasRole('TEACHER')")
public class QuestionController {

    @Autowired
    private QuestionService questionService;

    /**
     * 获取题目列表
     */
    @ApiOperation("获取题目列表")
    @GetMapping
    public Result<PageResult<Question>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String keyword) {
        PageResult<Question> result = questionService.getPage(page, size, type, difficulty, keyword);
        return Result.success(result);
    }

    /**
     * 获取题目详情
     */
    @ApiOperation("获取题目详情")
    @GetMapping("/{id}")
    public Result<Question> detail(@PathVariable Long id) {
        Question question = questionService.getById(id);
        if (question == null) {
            return Result.error("题目不存在");
        }
        return Result.success(question);
    }

    /**
     * 创建题目
     */
    @OperationLog(module = "题库管理", operation = "创建题目")
    @ApiOperation("创建题目")
    @PostMapping
    public Result<Question> create(@RequestBody @Valid QuestionDTO dto, HttpServletRequest request) {
        Long creatorId = (Long) request.getAttribute("userId");
        Question question = questionService.createQuestion(dto, creatorId);
        return Result.success("创建成功", question);
    }

    /**
     * 更新题目
     */
    @OperationLog(module = "题库管理", operation = "更新题目")
    @ApiOperation("更新题目")
    @PutMapping("/{id}")
    public Result<Question> update(@PathVariable Long id, @RequestBody @Valid QuestionDTO dto) {
        Question question = questionService.updateQuestion(id, dto);
        return Result.success("更新成功", question);
    }

    /**
     * 删除题目
     */
    @OperationLog(module = "题库管理", operation = "删除题目")
    @ApiOperation("删除题目")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        questionService.deleteQuestion(id);
        return Result.success("删除成功", null);
    }

    @OperationLog(module = "题库管理", operation = "批量删除题目")
    @ApiOperation("批量删除题目")
    @DeleteMapping("/batch")
    public Result<Void> batchDelete(@RequestBody List<Long> ids) {
        int success = 0, failed = 0;
        for (Long id : ids) {
            try { questionService.deleteQuestion(id); success++; }
            catch (Exception e) { failed++; }
        }
        return Result.success("删除完成：成功" + success + "个，失败" + failed + "个", null);
    }

    /**
     * 统计题型分布
     */
    @ApiOperation("统计题型分布")
    @GetMapping("/stats/type")
    public Result<List<Map<String, Object>>> countByType() {
        List<Map<String, Object>> result = questionService.countByType();
        return Result.success(result);
    }

    /**
     * 统计难度分布
     */
    @ApiOperation("统计难度分布")
    @GetMapping("/stats/difficulty")
    public Result<List<Map<String, Object>>> countByDifficulty() {
        List<Map<String, Object>> result = questionService.countByDifficulty();
        return Result.success(result);
    }

    /**
     * 下载导入模板
     */
    @ApiOperation("下载导入模板")
    @GetMapping("/import/template")
    public void downloadTemplate(HttpServletResponse response) throws Exception {
        byte[] data = questionService.generateTemplate();
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment;filename=" + URLEncoder.encode("题目导入模板.xlsx", StandardCharsets.UTF_8));
        response.getOutputStream().write(data);
        response.getOutputStream().flush();
    }

    /**
     * 上传预览
     */
    @ApiOperation("上传Excel预览")
    @PostMapping("/import/preview")
    public Result<Map<String, Object>> preview(@RequestParam("file") MultipartFile file) throws Exception {
        if (file.isEmpty()) {
            return Result.error("文件不能为空");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || (!filename.endsWith(".xlsx") && !filename.endsWith(".xls"))) {
            return Result.error("仅支持 .xlsx 或 .xls 格式");
        }
        Map<String, Object> result = questionService.parseImportExcel(file.getInputStream());
        return Result.success(result);
    }

    /**
     * 确认导入
     */
    @OperationLog(module = "题库管理", operation = "确认导入题目")
    @ApiOperation("确认导入题目")
    @PostMapping("/import/confirm")
    public Result<Map<String, Object>> confirmImport(
            @RequestBody List<Map<String, Object>> rows,
            HttpServletRequest request) {
        Long creatorId = (Long) request.getAttribute("userId");
        int count = questionService.batchImport(rows, creatorId);
        Map<String, Object> result = Map.of("importedCount", count);
        return Result.success("导入成功", result);
    }
}
