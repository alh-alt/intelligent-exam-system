package com.exam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.exam.dto.PaperDTO;
import com.exam.dto.RandomPaperDTO;
import com.exam.entity.Paper;
import com.exam.entity.PaperQuestion;
import com.exam.entity.Question;
import com.exam.exception.BusinessException;
import com.exam.mapper.PaperMapper;
import com.exam.mapper.PaperQuestionMapper;
import com.exam.common.PageResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 试卷服务
 */
@Slf4j
@Service
public class PaperService extends ServiceImpl<PaperMapper, Paper> {

    @Autowired
    private PaperQuestionMapper paperQuestionMapper;

    @Autowired
    private QuestionService questionService;

    @Autowired(required = false)
    private SimpMessagingTemplate messagingTemplate;

    /**
     * 分页查询试卷
     */
    public PageResult<Paper> getPage(Integer page, Integer size, String status, String keyword) {
        LambdaQueryWrapper<Paper> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(status)) {
            wrapper.eq(Paper::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Paper::getTitle, keyword);
        }

        wrapper.orderByDesc(Paper::getCreatedAt);

        Page<Paper> pageResult = this.page(new Page<>(page, size), wrapper);

        return PageResult.of(
                pageResult.getRecords(),
                pageResult.getTotal(),
                pageResult.getPages(),
                pageResult.getCurrent(),
                pageResult.getSize()
        );
    }

    /**
     * 创建试卷（手动组卷）
     */
    @Transactional
    public Paper createPaper(PaperDTO dto, Long creatorId) {
        // 计算总分
        double totalScore = 0;
        for (Double score : dto.getScores()) {
            totalScore += score;
        }

        // 创建试卷
        Paper paper = new Paper();
        paper.setTitle(dto.getTitle());
        paper.setTotalScore(totalScore);
        paper.setDuration(dto.getDuration());
        paper.setStatus("DRAFT");
        paper.setCreatorId(creatorId);
        this.save(paper);

        // 关联题目
        for (int i = 0; i < dto.getQuestionIds().size(); i++) {
            PaperQuestion pq = new PaperQuestion();
            pq.setPaperId(paper.getId());
            pq.setQuestionId(dto.getQuestionIds().get(i));
            pq.setScore(dto.getScores().get(i));
            pq.setSortOrder(i + 1);
            paperQuestionMapper.insert(pq);
        }

        return paper;
    }

    /**
     * 随机组卷（修复 SQL 注入风险）
     */
    @Transactional
    public Paper createRandomPaper(RandomPaperDTO dto, Long creatorId) {
        List<Long> questionIds = new ArrayList<>();
        List<Double> scores = new ArrayList<>();
        double totalScore = 0;

        // 根据规则抽题
        for (RandomPaperDTO.RandomRule rule : dto.getRules()) {
            // 使用 apply 参数化查询替代 last() 拼接，防止 SQL 注入
            LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(Question::getType, rule.getType());
            wrapper.apply("ORDER BY RAND() LIMIT {0}", rule.getCount());

            List<Question> questions = questionService.list(wrapper);
            if (questions.size() < rule.getCount()) {
                throw new BusinessException(rule.getType() + "题型题目不足，需要" + rule.getCount() + "道，当前仅有" + questions.size() + "道");
            }

            for (Question q : questions) {
                questionIds.add(q.getId());
                scores.add(rule.getScore());
                totalScore += rule.getScore();
            }
        }

        // 创建试卷
        Paper paper = new Paper();
        paper.setTitle(dto.getTitle());
        paper.setTotalScore(totalScore);
        paper.setDuration(dto.getDuration());
        paper.setStatus("DRAFT");
        paper.setCreatorId(creatorId);
        this.save(paper);

        // 关联题目
        for (int i = 0; i < questionIds.size(); i++) {
            PaperQuestion pq = new PaperQuestion();
            pq.setPaperId(paper.getId());
            pq.setQuestionId(questionIds.get(i));
            pq.setScore(scores.get(i));
            pq.setSortOrder(i + 1);
            paperQuestionMapper.insert(pq);
        }

        return paper;
    }

    /**
     * 发布试卷
     */
    public void publishPaper(Long id) {
        Paper paper = this.getById(id);
        if (paper == null) {
            throw new BusinessException("试卷不存在");
        }
        paper.setStatus("PUBLISHED");
        this.updateById(paper);

        // 通过 WebSocket 广播通知所有学生：有新试卷发布
        if (messagingTemplate != null) {
            try {
                Map<String, Object> notification = new HashMap<>();
                notification.put("type", "NEW_EXAM");
                notification.put("paperId", paper.getId());
                notification.put("title", paper.getTitle());
                notification.put("totalScore", paper.getTotalScore());
                notification.put("duration", paper.getDuration());
                notification.put("timestamp", System.currentTimeMillis());

                messagingTemplate.convertAndSend("/topic/exams", notification);
                log.info("已推送新试卷通知: paperId={}, title={}", paper.getId(), paper.getTitle());
            } catch (Exception e) {
                log.warn("推送新试卷通知失败: paperId={}", paper.getId(), e);
            }
        }
    }

    /**
     * 获取试卷详情（包含题目）
     */
    public Paper getPaperDetail(Long id) {
        Paper paper = this.getById(id);
        if (paper == null) {
            throw new BusinessException("试卷不存在");
        }
        return paper;
    }

    /**
     * 获取试卷题目列表
     */
    public List<PaperQuestion> getPaperQuestions(Long paperId) {
        return paperQuestionMapper.selectByPaperId(paperId);
    }

    /**
     * 删除试卷
     */
    @Transactional
    public void deletePaper(Long id) {
        Paper paper = this.getById(id);
        if (paper == null) {
            throw new BusinessException("试卷不存在");
        }

        // 删除关联关系
        LambdaQueryWrapper<PaperQuestion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PaperQuestion::getPaperId, id);
        paperQuestionMapper.delete(wrapper);

        // 删除试卷
        this.removeById(id);
    }

    /**
     * 获取试卷中每道题的分值映射（供 ExamService 使用）
     */
    public java.util.Map<Long, Double> getQuestionScoreMap(Long paperId) {
        LambdaQueryWrapper<PaperQuestion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PaperQuestion::getPaperId, paperId);
        List<PaperQuestion> paperQuestions = paperQuestionMapper.selectList(wrapper);
        return paperQuestions.stream()
                .collect(java.util.stream.Collectors.toMap(PaperQuestion::getQuestionId, PaperQuestion::getScore));
    }
}
