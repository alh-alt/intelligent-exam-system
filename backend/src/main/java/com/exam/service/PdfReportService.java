package com.exam.service;

import com.exam.entity.*;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * PDF 报告生成服务
 *
 * 使用 OpenPDF（Apache 2.0 协议）
 * 支持：成绩单、考试分析报告
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PdfReportService {

    private static final DateTimeFormatter DT_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * 生成学生成绩单 PDF
     */
    public byte[] generateScoreReport(Long studentId, User student,
                                       List<Map<String, Object>> scoreRecords) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 50, 50, 50, 50);
        PdfWriter.getInstance(document, out);
        document.open();

        // 中文字体
        Font titleFont = FontFactory.getFont("STSong-Light", "UniGB-UCS2-H", 20, Font.BOLD);
        Font headerFont = FontFactory.getFont("STSong-Light", "UniGB-UCS2-H", 12, Font.BOLD);
        Font bodyFont = FontFactory.getFont("STSong-Light", "UniGB-UCS2-H", 10, Font.NORMAL);
        Font smallFont = FontFactory.getFont("STSong-Light", "UniGB-UCS2-H", 8, Font.NORMAL);

        // ===== 标题 =====
        Paragraph title = new Paragraph("成绩单", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(16);
        document.add(title);

        // ===== 学生信息 =====
        PdfPTable infoTable = new PdfPTable(4);
        infoTable.setWidthPercentage(100);
        infoTable.setSpacingAfter(12);
        infoTable.setWidths(new float[]{1.5f, 3, 1.5f, 3});

        addInfoCell(infoTable, "姓名", headerFont);
        addInfoCell(infoTable, student.getRealName() != null ? student.getRealName() : "-", bodyFont);
        addInfoCell(infoTable, "学号", headerFont);
        addInfoCell(infoTable, student.getUsername(), bodyFont);
        addInfoCell(infoTable, "邮箱", headerFont);
        addInfoCell(infoTable, student.getEmail() != null ? student.getEmail() : "-", bodyFont);
        addInfoCell(infoTable, "生成时间", headerFont);
        addInfoCell(infoTable, java.time.LocalDateTime.now().format(DT_FORMAT), bodyFont);

        document.add(infoTable);

        // ===== 成绩列表 =====
        PdfPTable table = new PdfPTable(5);
        table.setWidthPercentage(100);
        table.setSpacingAfter(12);
        table.setWidths(new float[]{3, 1.5f, 1.5f, 1.5f, 1.5f});

        // 表头
        String[] headers = {"试卷名称", "总分", "得分", "得分率", "提交时间"};
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
            cell.setBackgroundColor(new java.awt.Color(240, 245, 255));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(6);
            table.addCell(cell);
        }

        // 数据行
        for (Map<String, Object> record : scoreRecords) {
            PdfPCell nameCell = new PdfPCell(new Phrase(
                    String.valueOf(record.getOrDefault("paperTitle", "-")), bodyFont));
            table.addCell(nameCell);

            PdfPCell totalCell = new PdfPCell(new Phrase(
                    String.format("%.1f", record.getOrDefault("totalScore", 0.0)), bodyFont));
            totalCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(totalCell);

            PdfPCell scoreCell = new PdfPCell(new Phrase(
                    String.format("%.1f", record.getOrDefault("score", 0.0)), bodyFont));
            scoreCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(scoreCell);

            Object rateObj = record.get("scoreRate");
            String rateStr = rateObj != null ? String.format("%.1f%%", ((Number) rateObj).doubleValue() * 100) : "-";
            PdfPCell rateCell = new PdfPCell(new Phrase(rateStr, bodyFont));
            rateCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(rateCell);

            Object timeObj = record.get("submitTime");
            String timeStr = timeObj != null ? timeObj.toString() : "-";
            PdfPCell timeCell = new PdfPCell(new Phrase(timeStr, smallFont));
            timeCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(timeCell);
        }

        document.add(table);

        // ===== 页脚 =====
        Paragraph footer = new Paragraph("本报告由智能在线考试系统自动生成", smallFont);
        footer.setAlignment(Element.ALIGN_CENTER);
        document.add(footer);

        document.close();
        return out.toByteArray();
    }

    /**
     * 生成考试分析报告（含每题详情和教师评语）
     */
    public byte[] generateExamAnalysis(ExamRecord examRecord, Paper paper, User student,
                                        List<Map<String, Object>> answerDetails) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 50, 50, 50, 50);
        PdfWriter.getInstance(document, out);
        document.open();

        Font titleFont = FontFactory.getFont("STSong-Light", "UniGB-UCS2-H", 18, Font.BOLD);
        Font subtitleFont = FontFactory.getFont("STSong-Light", "UniGB-UCS2-H", 14, Font.BOLD);
        Font bodyFont = FontFactory.getFont("STSong-Light", "UniGB-UCS2-H", 10, Font.NORMAL);
        Font boldFont = FontFactory.getFont("STSong-Light", "UniGB-UCS2-H", 10, Font.BOLD);

        // 标题
        Paragraph title = new Paragraph("考试分析报告", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(20);
        document.add(title);

        // 考试概览
        Paragraph overview = new Paragraph("考试概览", subtitleFont);
        overview.setSpacingAfter(10);
        document.add(overview);

        document.add(new Paragraph("试卷：" + (paper != null ? paper.getTitle() : "-"), bodyFont));
        document.add(new Paragraph("考生：" + (student.getRealName() != null ? student.getRealName() : student.getUsername()), bodyFont));
        document.add(new Paragraph("得分：" + String.format("%.1f", examRecord.getScore() != null ? examRecord.getScore() : 0)
                + " / " + String.format("%.1f", paper != null ? paper.getTotalScore() : 0), bodyFont));
        String rate = paper != null && paper.getTotalScore() > 0
                ? String.format("%.1f%%", examRecord.getScore() / paper.getTotalScore() * 100) : "-";
        document.add(new Paragraph("得分率：" + rate, bodyFont));
        document.add(new Paragraph("交卷时间：" + (examRecord.getSubmitTime() != null
                ? examRecord.getSubmitTime().format(DT_FORMAT) : "-"), bodyFont));
        document.add(new Paragraph(" "));

        // 答题详情
        Paragraph detailTitle = new Paragraph("答题详情", subtitleFont);
        detailTitle.setSpacingAfter(10);
        document.add(detailTitle);

        int index = 1;
        for (Map<String, Object> detail : answerDetails) {
            String correctIcon = detail.get("isCorrect") != null
                    && Integer.valueOf(1).equals(detail.get("isCorrect")) ? "✓" : "✗";

            Paragraph q = new Paragraph(index + ". [" + correctIcon + "] "
                    + detail.getOrDefault("content", ""), boldFont);
            q.setSpacingBefore(8);
            document.add(q);

            document.add(new Paragraph("   你的答案：" + detail.getOrDefault("userAnswer", "未作答"), bodyFont));

            Object correctAnswer = detail.get("correctAnswer");
            if (correctAnswer != null) {
                document.add(new Paragraph("   正确答案：" + correctAnswer, bodyFont));
            }

            Object score = detail.get("score");
            if (score != null) {
                document.add(new Paragraph("   得分：" + score, bodyFont));
            }
            index++;
        }

        document.add(new Paragraph(" "));
        Paragraph footer = new Paragraph("本报告由智能在线考试系统自动生成 | 仅作为学习参考",
                FontFactory.getFont("STSong-Light", "UniGB-UCS2-H", 8));
        footer.setAlignment(Element.ALIGN_CENTER);
        document.add(footer);

        document.close();
        return out.toByteArray();
    }

    private void addInfoCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(4);
        cell.setBorder(Rectangle.NO_BORDER);
        table.addCell(cell);
    }
}
