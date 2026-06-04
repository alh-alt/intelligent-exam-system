package com.exam.service;

import com.exam.entity.ExamRecord;
import com.exam.entity.Paper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 考试倒计时 WebSocket 推送服务
 *
 * 每 5 秒向正在考试的学生推送权威倒计时（服务端时间），
 * 防止客户端通过修改浏览器时间作弊延长考试。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamCountdownService {

    private final SimpMessagingTemplate messagingTemplate;
    private final ExamService examService;
    private final PaperService paperService;

    // 记录已发送过 5 分钟警告的考试（防止重复推送）
    private final Set<Long> warnedExams = new java.util.concurrent.ConcurrentHashMap<Long, Boolean>().newKeySet();

    /**
     * 每 5 秒向进行中的考试推送倒计时
     */
    @Scheduled(fixedRate = 5000)
    public void pushCountdown() {
        try {
            List<ExamRecord> records = examService.list(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ExamRecord>()
                            .eq(ExamRecord::getStatus, "IN_PROGRESS")
                            .isNotNull(ExamRecord::getStartTime)
            );

            for (ExamRecord record : records) {
                try {
                    Paper paper = paperService.getById(record.getPaperId());
                    if (paper == null || paper.getDuration() == null) continue;

                    LocalDateTime deadline = record.getStartTime().plusMinutes(paper.getDuration());
                    long remainingSeconds = ChronoUnit.SECONDS.between(LocalDateTime.now(), deadline);

                    if (remainingSeconds < 0) remainingSeconds = 0;

                    Map<String, Object> payload = new HashMap<>();
                    payload.put("type", "COUNTDOWN");
                    payload.put("examRecordId", record.getId());
                    payload.put("remainingSeconds", remainingSeconds);
                    payload.put("serverTime", System.currentTimeMillis());

                    // 推送到该学生的专属频道
                    messagingTemplate.convertAndSend(
                            "/topic/exam/" + record.getStudentId(), payload);

                    // 剩余 5 分钟时推送警告（使用范围判断，避免精确相等错过）
                    if (remainingSeconds <= 300 && remainingSeconds > 295
                            && warnedExams.add(record.getId())) {
                        Map<String, Object> warning = new HashMap<>();
                        warning.put("type", "TIME_WARNING");
                        warning.put("message", "距离考试结束还有 5 分钟！");
                        warning.put("examRecordId", record.getId());
                        messagingTemplate.convertAndSend(
                                "/topic/exam/" + record.getStudentId(), warning);
                    }

                } catch (Exception e) {
                    log.debug("推送倒计时失败 examRecordId={}", record.getId(), e);
                }
            }
        } catch (Exception e) {
            log.debug("倒计时推送定时任务异常", e);
        }
    }

    /**
     * 考试状态变更通知（交卷、批改完成等）
     */
    public void notifyExamStatusChange(Long studentId, String type, String message) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("type", type);
        payload.put("message", message);
        payload.put("timestamp", System.currentTimeMillis());
        messagingTemplate.convertAndSend("/topic/exam/" + studentId, payload);
    }
}
