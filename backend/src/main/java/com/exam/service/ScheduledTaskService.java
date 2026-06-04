package com.exam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.exam.entity.ExamRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时任务服务
 *
 * 包含：
 * 1. 考试自动收卷（每30秒检查一次，到时间自动提交）
 * 2. 过期数据清理
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduledTaskService {

    private final ExamService examService;

    /**
     * 考试自动收卷
     * 每 30 秒扫描一次，将超时的 IN_PROGRESS 考试自动提交
     */
    @Scheduled(fixedDelayString = "${exam.schedule.auto-submit-interval:30000}")
    public void autoSubmitTimedOutExams() {
        try {
            LambdaQueryWrapper<ExamRecord> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ExamRecord::getStatus, "IN_PROGRESS");
            List<ExamRecord> records = examService.list(wrapper);

            if (records.isEmpty()) return;

            int submitted = 0;
            for (ExamRecord record : records) {
                try {
                    examService.autoSubmitIfTimedOut(record);
                    submitted++;
                } catch (Exception e) {
                    log.error("自动收卷失败 examRecordId={}", record.getId(), e);
                }
            }
            if (submitted > 0) {
                log.info("自动收卷检查完成, 处理 {} 条进行中的考试", submitted);
            }
        } catch (Exception e) {
            log.error("自动收卷定时任务异常", e);
        }
    }

    /**
     * 每 6 小时清理一次过期数据（兜底清理）
     */
    @Scheduled(cron = "0 0 */6 * * ?")
    public void cleanExpiredData() {
        log.info("开始清理过期数据...");
        // Redis TTL 自动过期处理了大部分情况
        // 此处可扩展：清理临时文件、归档历史数据、清理过期的 NOT_STARTED 考试记录等
        log.info("过期数据清理完成");
    }

    /**
     * 每分钟输出一次心跳日志（监控存活）
     */
    @Scheduled(fixedRate = 60000)
    public void heartbeat() {
        log.debug("定时任务心跳 - {}", LocalDateTime.now());
    }
}
