package com.exam.controller;

import com.exam.common.Result;
import com.exam.entity.ExamRecord;
import com.exam.entity.Paper;
import com.exam.entity.User;
import com.exam.service.ExamService;
import com.exam.service.PaperService;
import com.exam.service.PdfReportService;
import com.exam.service.UserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 报告导出控制器
 */
@Api(tags = "报告导出")
@Validated
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ExamService examService;
    private final UserService userService;
    private final PaperService paperService;
    private final PdfReportService pdfReportService;

    /**
     * 导出学生成绩单 PDF
     */
    @ApiOperation("导出成绩单PDF")
    @GetMapping("/score-report")
    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER')")
    public ResponseEntity<byte[]> exportScoreReport(HttpServletRequest request) {
        try {
            Long userId = (Long) request.getAttribute("userId");
            User student = userService.getById(userId);

            com.exam.common.PageResult<Map<String, Object>> scores =
                    examService.getStudentScores(userId, 1, 100);
            byte[] pdfBytes = pdfReportService.generateScoreReport(userId, student, scores.getRecords());

            String filename = URLEncoder.encode(
                    (student.getRealName() != null ? student.getRealName() : "学生") + "_成绩单.pdf",
                    StandardCharsets.UTF_8);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename*=UTF-8''" + filename)
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes);
        } catch (Exception e) {
            throw new RuntimeException("PDF生成失败: " + e.getMessage(), e);
        }
    }

    /**
     * 导出单次考试分析报告 PDF
     */
    @ApiOperation("导出考试分析报告PDF")
    @GetMapping("/exam-analysis/{examRecordId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER')")
    public ResponseEntity<byte[]> exportExamAnalysis(@PathVariable Long examRecordId,
                                                      HttpServletRequest request) {
        try {
            Long userId = (Long) request.getAttribute("userId");
            ExamRecord record = examService.getById(examRecordId);

            if (record == null) {
                throw new RuntimeException("考试记录不存在");
            }

            // 学生只能导出自己的报告
            String role = (String) request.getAttribute("role");
            if ("STUDENT".equals(role) && !record.getStudentId().equals(userId)) {
                return ResponseEntity.status(403).build();
            }

            User student = userService.getById(record.getStudentId());
            Paper paper = paperService.getById(record.getPaperId());
            Map<String, Object> scoreDetail = examService.getScoreDetail(examRecordId);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> answers =
                    (List<Map<String, Object>>) scoreDetail.get("answerRecords");

            byte[] pdfBytes = pdfReportService.generateExamAnalysis(record, paper, student, answers);

            String filename = URLEncoder.encode("考试分析报告_" + examRecordId + ".pdf",
                    StandardCharsets.UTF_8);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename*=UTF-8''" + filename)
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes);
        } catch (Exception e) {
            throw new RuntimeException("PDF生成失败: " + e.getMessage(), e);
        }
    }
}
