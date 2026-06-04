package com.exam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.exam.entity.Question;
import com.exam.entity.WrongQuestion;
import com.exam.exception.BusinessException;
import com.exam.mapper.WrongQuestionMapper;
import com.exam.common.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 错题服务
 */
@Service
public class WrongQuestionService extends ServiceImpl<WrongQuestionMapper, WrongQuestion> {

    @Autowired
    private QuestionService questionService;

    /**
     * 获取学生错题列表（支持题型/难度筛选）
     */
    public PageResult<Map<String, Object>> getWrongQuestions(Long studentId, Integer page, Integer size,
                                                              String filterType, String filterDifficulty) {
        // 先获取该学生所有错题关联的题目ID（用于筛选）
        LambdaQueryWrapper<WrongQuestion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WrongQuestion::getStudentId, studentId);
        wrapper.orderByDesc(WrongQuestion::getLastWrongTime);

        // 如果指定了筛选条件，需要先过滤 question
        Set<Long> filteredQuestionIds = null;
        if ((filterType != null && !filterType.isEmpty()) ||
            (filterDifficulty != null && !filterDifficulty.isEmpty())) {
            LambdaQueryWrapper<Question> qWrapper = new LambdaQueryWrapper<>();
            if (filterType != null && !filterType.isEmpty()) {
                qWrapper.eq(Question::getType, filterType);
            }
            if (filterDifficulty != null && !filterDifficulty.isEmpty()) {
                qWrapper.eq(Question::getDifficulty, filterDifficulty);
            }
            filteredQuestionIds = questionService.list(qWrapper).stream()
                    .map(Question::getId)
                    .collect(Collectors.toSet());
            if (filteredQuestionIds.isEmpty()) {
                return PageResult.of(Collections.emptyList(), 0L, 0L, (long) page, (long) size);
            }
            wrapper.in(WrongQuestion::getQuestionId, filteredQuestionIds);
        }

        Page<WrongQuestion> pageResult = this.page(new Page<>(page, size), wrapper);

        // 批量获取关联的题目信息，避免 N+1
        Set<Long> questionIds = pageResult.getRecords().stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> questionMap = questionIds.isEmpty()
                ? Collections.emptyMap()
                : questionService.listByIds(questionIds).stream()
                    .collect(Collectors.toMap(Question::getId, q -> q));

        List<Map<String, Object>> records = new ArrayList<>();
        for (WrongQuestion wq : pageResult.getRecords()) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", wq.getId());
            map.put("wrongCount", wq.getWrongCount());
            map.put("lastWrongTime", wq.getLastWrongTime());

            Question question = questionMap.get(wq.getQuestionId());
            if (question != null) {
                map.put("questionId", question.getId());
                map.put("content", question.getContent());
                map.put("type", question.getType());
                map.put("difficulty", question.getDifficulty());
                map.put("options", question.getOptions());
                map.put("answer", question.getAnswer());
                map.put("analysis", question.getAnalysis());
                map.put("score", question.getScore());
            }

            records.add(map);
        }

        return PageResult.of(records, pageResult.getTotal(), pageResult.getPages(), pageResult.getCurrent(), pageResult.getSize());
    }

    /**
     * 获取学生的错题列表（不分页，供 AI 助手使用）
     */
    public List<WrongQuestion> getByStudentId(Long studentId) {
        LambdaQueryWrapper<WrongQuestion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WrongQuestion::getStudentId, studentId);
        wrapper.orderByDesc(WrongQuestion::getLastWrongTime);
        return this.list(wrapper);
    }

    /**
     * 获取错题数量
     */
    public int getWrongCount(Long studentId) {
        return this.baseMapper.countByStudentId(studentId);
    }

    /**
     * 删除错题记录（需校验归属）
     */
    public void deleteWrongQuestion(Long id, Long studentId) {
        WrongQuestion wq = this.getById(id);
        if (wq == null) {
            throw new BusinessException("错题记录不存在");
        }
        // 校验归属权限
        if (!wq.getStudentId().equals(studentId)) {
            throw new BusinessException(403, "无权操作此错题记录");
        }
        this.removeById(id);
    }
}
