package com.exam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.exam.entity.*;
import com.exam.exception.BusinessException;
import com.exam.mapper.AnswerRecordMapper;
import com.exam.mapper.ExamRecordMapper;
import com.exam.mapper.PaperQuestionMapper;
import com.exam.mapper.WrongQuestionMapper;
import com.exam.common.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 考试服务
 */
@Service
public class ExamService extends ServiceImpl<ExamRecordMapper, ExamRecord> {

    @Autowired
    private AnswerRecordMapper answerRecordMapper;

    @Autowired
    private WrongQuestionMapper wrongQuestionMapper;

    @Autowired
    private PaperService paperService;

    @Autowired
    private QuestionService questionService;

    @Autowired
    private PaperQuestionMapper paperQuestionMapper;

    @Autowired
    private UserService userService;

    /**
     * 开始考试
     */
    @Transactional
    public ExamRecord startExam(Long studentId, Long paperId, Long courseId) {
        // 检查是否已有进行中的考试
        LambdaQueryWrapper<ExamRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExamRecord::getStudentId, studentId);
        wrapper.eq(ExamRecord::getPaperId, paperId);
        wrapper.eq(ExamRecord::getStatus, "IN_PROGRESS");
        ExamRecord existing = this.getOne(wrapper);

        if (existing != null) {
            return existing;
        }

        // 创建考试记录
        ExamRecord record = new ExamRecord();
        record.setStudentId(studentId);
        record.setPaperId(paperId);
        record.setCourseId(courseId);
        record.setStartTime(LocalDateTime.now());
        record.setStatus("IN_PROGRESS");
        record.setIsGraded(0);
        this.save(record);

        return record;
    }

    /**
     * 获取某次考试的所有答题记录（供断线重连恢复用）
     */
    public List<AnswerRecord> getAnswerRecords(Long examRecordId) {
        LambdaQueryWrapper<AnswerRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerRecord::getExamRecordId, examRecordId);
        return answerRecordMapper.selectList(wrapper);
    }

    /**
     * 保存答案
     */
    @Transactional
    public void saveAnswers(Long examRecordId, List<Map<String, String>> answers) {
        ExamRecord record = this.getById(examRecordId);
        if (record == null) {
            throw new BusinessException("考试记录不存在");
        }
        if (!"IN_PROGRESS".equals(record.getStatus())) {
            throw new BusinessException("考试已结束，无法保存答案");
        }

        // 先查出该考试所有已有答案，减少 N+1 查询
        LambdaQueryWrapper<AnswerRecord> existingWrapper = new LambdaQueryWrapper<>();
        existingWrapper.eq(AnswerRecord::getExamRecordId, examRecordId);
        List<AnswerRecord> existingAnswers = answerRecordMapper.selectList(existingWrapper);
        Map<Long, AnswerRecord> existingMap = existingAnswers.stream()
                .collect(Collectors.toMap(AnswerRecord::getQuestionId, ar -> ar, (a, b) -> a));

        for (Map<String, String> answer : answers) {
            Long questionId = Long.parseLong(answer.get("questionId"));
            String userAnswer = answer.get("answer");

            AnswerRecord existing = existingMap.get(questionId);
            if (existing != null) {
                existing.setUserAnswer(userAnswer);
                answerRecordMapper.updateById(existing);
            } else {
                AnswerRecord record1 = new AnswerRecord();
                record1.setExamRecordId(examRecordId);
                record1.setQuestionId(questionId);
                record1.setUserAnswer(userAnswer);
                answerRecordMapper.insert(record1);
            }
        }
    }

    /**
     * 交卷
     */
    @Transactional
    public ExamRecord submitExam(Long examRecordId) {
        ExamRecord record = this.getById(examRecordId);
        if (record == null) {
            throw new BusinessException("考试记录不存在");
        }
        if (!"IN_PROGRESS".equals(record.getStatus())) {
            throw new BusinessException("考试已结束");
        }

        record.setSubmitTime(LocalDateTime.now());
        record.setStatus("SUBMITTED");

        // 自动批改客观题
        double totalScore = autoGrade(record);

        // 检查是否有主观题（批量查询，避免 N+1）
        LambdaQueryWrapper<AnswerRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerRecord::getExamRecordId, examRecordId);
        List<AnswerRecord> answerRecords = answerRecordMapper.selectList(wrapper);

        // 批量获取所有关联题目
        Set<Long> questionIds = answerRecords.stream()
                .map(AnswerRecord::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> questionMap = questionIds.isEmpty()
                ? Collections.emptyMap()
                : questionService.listByIds(questionIds).stream()
                    .collect(Collectors.toMap(Question::getId, q -> q));

        boolean hasSubjective = false;
        for (AnswerRecord ar : answerRecords) {
            Question question = questionMap.get(ar.getQuestionId());
            if (question != null && "SHORT_ANSWER".equals(question.getType())) {
                hasSubjective = true;
                break;
            }
        }

        if (!hasSubjective) {
            // 全部是客观题，直接批改完成
            record.setScore(totalScore);
            record.setStatus("GRADED");
            record.setIsGraded(1);
        }

        this.updateById(record);

        // 记录错题
        saveWrongQuestions(record.getStudentId(), answerRecords);

        return record;
    }

    /**
     * 自动批改客观题（使用 paper_question 中的分值）
     */
    private double autoGrade(ExamRecord record) {
        LambdaQueryWrapper<AnswerRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerRecord::getExamRecordId, record.getId());
        List<AnswerRecord> answerRecords = answerRecordMapper.selectList(wrapper);

        if (answerRecords.isEmpty()) {
            return 0;
        }

        // 批量获取题目信息
        Set<Long> questionIds = answerRecords.stream()
                .map(AnswerRecord::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> questionMap = questionService.listByIds(questionIds).stream()
                .collect(Collectors.toMap(Question::getId, q -> q));

        // 批量获取试卷题目关联（paper_question 中的分值才是该试卷中该题的正确分值）
        LambdaQueryWrapper<PaperQuestion> pqWrapper = new LambdaQueryWrapper<>();
        pqWrapper.eq(PaperQuestion::getPaperId, record.getPaperId());
        List<PaperQuestion> paperQuestions = paperQuestionMapper.selectList(pqWrapper);
        Map<Long, Double> scoreMap = paperQuestions.stream()
                .collect(Collectors.toMap(PaperQuestion::getQuestionId, PaperQuestion::getScore));

        double totalScore = 0;

        for (AnswerRecord answerRecord : answerRecords) {
            Question question = questionMap.get(answerRecord.getQuestionId());
            if (question == null) continue;

            String type = question.getType();
            String correctAnswer = question.getAnswer();
            String userAnswer = answerRecord.getUserAnswer();

            boolean isCorrect = false;

            if ("SINGLE".equals(type) || "JUDGE".equals(type)) {
                isCorrect = correctAnswer != null && correctAnswer.equalsIgnoreCase(userAnswer);
            } else if ("MULTIPLE".equals(type)) {
                // 多选题：排序后比较，避免顺序导致误判
                isCorrect = correctAnswer != null && userAnswer != null
                        && sortAnswer(correctAnswer).equalsIgnoreCase(sortAnswer(userAnswer));
            } else if ("FILL".equals(type)) {
                // 填空题：忽略空格后比较
                isCorrect = userAnswer != null && correctAnswer != null
                        && correctAnswer.trim().equalsIgnoreCase(userAnswer.trim());
            }
            // 简答题不自动批改

            answerRecord.setIsCorrect(isCorrect ? 1 : 0);
            // 使用 paper_question 中该题在此试卷的分值
            Double paperQuestionScore = scoreMap.getOrDefault(answerRecord.getQuestionId(), question.getScore());
            if (isCorrect) {
                answerRecord.setScore(paperQuestionScore);
                totalScore += paperQuestionScore;
            } else {
                answerRecord.setScore(0.0);
            }
            answerRecordMapper.updateById(answerRecord);
        }

        return totalScore;
    }

    /**
     * 记录错题
     */
    private void saveWrongQuestions(Long studentId, List<AnswerRecord> answerRecords) {
        for (AnswerRecord answerRecord : answerRecords) {
            if (answerRecord.getIsCorrect() != null && answerRecord.getIsCorrect() == 0) {
                LambdaQueryWrapper<WrongQuestion> wrapper = new LambdaQueryWrapper<>();
                wrapper.eq(WrongQuestion::getStudentId, studentId);
                wrapper.eq(WrongQuestion::getQuestionId, answerRecord.getQuestionId());
                WrongQuestion existing = wrongQuestionMapper.selectOne(wrapper);

                if (existing != null) {
                    existing.setWrongCount(existing.getWrongCount() + 1);
                    existing.setLastWrongTime(LocalDateTime.now());
                    wrongQuestionMapper.updateById(existing);
                } else {
                    WrongQuestion wq = new WrongQuestion();
                    wq.setStudentId(studentId);
                    wq.setQuestionId(answerRecord.getQuestionId());
                    wq.setWrongCount(1);
                    wq.setLastWrongTime(LocalDateTime.now());
                    wrongQuestionMapper.insert(wq);
                }
            }
        }
    }

    @Autowired
    private DeepSeekService deepSeekService;

    /**
     * AI 辅助批改——仅对主观题生成评分建议
     */
    public List<Map<String, Object>> aiGradeExam(Long examRecordId) {
        ExamRecord record = this.getById(examRecordId);
        if (record == null) {
            throw new BusinessException("考试记录不存在");
        }

        // 查询试卷题目关联，获取每题满分
        LambdaQueryWrapper<PaperQuestion> pqWrapper = new LambdaQueryWrapper<>();
        pqWrapper.eq(PaperQuestion::getPaperId, record.getPaperId());
        List<PaperQuestion> paperQuestions = paperQuestionMapper.selectList(pqWrapper);
        Map<Long, Double> questionMaxScoreMap = paperQuestions.stream()
                .collect(Collectors.toMap(PaperQuestion::getQuestionId, PaperQuestion::getScore));

        // 获取所有答题记录
        LambdaQueryWrapper<AnswerRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerRecord::getExamRecordId, examRecordId);
        List<AnswerRecord> allAnswers = answerRecordMapper.selectList(wrapper);

        // 批量获取题目
        Set<Long> questionIds = allAnswers.stream()
                .map(AnswerRecord::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> questionMap = questionIds.isEmpty()
                ? Collections.emptyMap()
                : questionService.listByIds(questionIds).stream()
                    .collect(Collectors.toMap(Question::getId, q -> q));

        List<Map<String, Object>> results = new ArrayList<>();
        for (AnswerRecord ar : allAnswers) {
            Question question = questionMap.get(ar.getQuestionId());
            if (question == null || !"SHORT_ANSWER".equals(question.getType())) continue;

            Double maxScore = questionMaxScoreMap.getOrDefault(ar.getQuestionId(), question.getScore());
            Map<String, Object> aiResult = deepSeekService.gradeSubjectiveQuestion(
                    question.getContent(),
                    question.getAnswer(),
                    ar.getUserAnswer(),
                    maxScore);

            Map<String, Object> item = new HashMap<>();
            item.put("answerRecordId", ar.getId());
            item.put("questionContent", question.getContent());
            item.put("studentAnswer", ar.getUserAnswer());
            item.put("correctAnswer", question.getAnswer());
            item.put("maxScore", maxScore);
            item.put("suggestedScore", aiResult.get("suggestedScore"));
            item.put("reasoning", aiResult.get("reasoning"));
            item.put("suggestion", aiResult.get("suggestion"));
            results.add(item);
        }

        return results;
    }

    /**
     * 教师批改主观题（简化正确分数聚合逻辑）
     */
    @Transactional
    public void gradeExam(Long examRecordId, List<Map<String, Object>> grades) {
        ExamRecord record = this.getById(examRecordId);
        if (record == null) {
            throw new BusinessException("考试记录不存在");
        }

        // 查询试卷题目关联，获取每题的满分分值
        LambdaQueryWrapper<PaperQuestion> pqWrapper = new LambdaQueryWrapper<>();
        pqWrapper.eq(PaperQuestion::getPaperId, record.getPaperId());
        List<PaperQuestion> paperQuestions = paperQuestionMapper.selectList(pqWrapper);
        Map<Long, Double> questionMaxScoreMap = paperQuestions.stream()
                .collect(Collectors.toMap(PaperQuestion::getQuestionId, PaperQuestion::getScore));

        // 批量获取该考试的所有答题记录
        LambdaQueryWrapper<AnswerRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerRecord::getExamRecordId, examRecordId);
        List<AnswerRecord> allAnswers = answerRecordMapper.selectList(wrapper);

        // 构建 answerRecordId -> AnswerRecord 映射
        Map<Long, AnswerRecord> answerMap = allAnswers.stream()
                .collect(Collectors.toMap(AnswerRecord::getId, ar -> ar));

        // 构建本次批改的 answerRecordId -> score 映射，同时校验得分不超上限
        Map<Long, Double> gradeMap = new HashMap<>();
        for (Map<String, Object> grade : grades) {
            Long answerRecordId = Long.parseLong(grade.get("answerRecordId").toString());
            Double score = Double.parseDouble(grade.get("score").toString());

            // 校验得分不能超过题目的试卷分值
            AnswerRecord ar = answerMap.get(answerRecordId);
            if (ar != null) {
                Double maxScore = questionMaxScoreMap.get(ar.getQuestionId());
                if (maxScore != null && score > maxScore) {
                    throw new BusinessException("得分不能超过题目总分（" + maxScore + "分）");
                }
            }

            if (score < 0) {
                throw new BusinessException("得分不能为负数");
            }

            gradeMap.put(answerRecordId, score);
        }

        double totalScore = 0;

        for (AnswerRecord ar : allAnswers) {
            if (gradeMap.containsKey(ar.getId())) {
                // 本次批改的题目
                Double score = gradeMap.get(ar.getId());
                ar.setScore(score);
                ar.setIsCorrect(score > 0 ? 1 : 0);
                answerRecordMapper.updateById(ar);
                totalScore += score;
            } else {
                // 客观题（未在本次批改列表中），保留已有分数
                if (ar.getScore() != null) {
                    totalScore += ar.getScore();
                }
            }
        }

        record.setScore(totalScore);
        record.setIsGraded(1);
        record.setStatus("GRADED");
        this.updateById(record);
    }

    /**
     * 学生端成绩统计（全部数据，不受分页影响）
     */
    public Map<String, Object> getStudentScoreStats(Long studentId) {
        LambdaQueryWrapper<ExamRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExamRecord::getStudentId, studentId);
        wrapper.eq(ExamRecord::getStatus, "GRADED");
        List<ExamRecord> allRecords = this.list(wrapper);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalCount", allRecords.size());

        double avgScore = allRecords.stream()
                .mapToDouble(r -> r.getScore() != null ? r.getScore() : 0)
                .average()
                .orElse(0);
        stats.put("avgScore", Math.round(avgScore * 10.0) / 10.0);

        double maxScore = allRecords.stream()
                .mapToDouble(r -> r.getScore() != null ? r.getScore() : 0)
                .max()
                .orElse(0);
        stats.put("maxScore", maxScore);

        // 及格率
        long passCount = allRecords.stream()
                .filter(r -> r.getScore() != null && r.getScore() > 0)
                .count();
        stats.put("passRate", allRecords.isEmpty() ? 0
                : Math.round((double) passCount / allRecords.size() * 100));

        return stats;
    }

    /**
     * 获取学生成绩列表
     */
    public PageResult<Map<String, Object>> getStudentScores(Long studentId, Integer page, Integer size) {
        LambdaQueryWrapper<ExamRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExamRecord::getStudentId, studentId);
        wrapper.eq(ExamRecord::getStatus, "GRADED");
        wrapper.orderByDesc(ExamRecord::getSubmitTime);

        Page<ExamRecord> pageResult = this.page(new Page<>(page, size), wrapper);

        // 批量获取试卷信息，避免 N+1
        Set<Long> paperIds = pageResult.getRecords().stream()
                .map(ExamRecord::getPaperId)
                .collect(Collectors.toSet());
        Map<Long, Paper> paperMap = paperIds.isEmpty()
                ? Collections.emptyMap()
                : paperService.listByIds(paperIds).stream()
                    .collect(Collectors.toMap(Paper::getId, p -> p));

        List<Map<String, Object>> records = new ArrayList<>();
        for (ExamRecord record : pageResult.getRecords()) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", record.getId());
            map.put("score", record.getScore());
            map.put("submitTime", record.getSubmitTime());

            Paper paper = paperMap.get(record.getPaperId());
            if (paper != null) {
                map.put("paperTitle", paper.getTitle());
                map.put("totalScore", paper.getTotalScore());
                // 防止除零
                map.put("scoreRate", paper.getTotalScore() != null && paper.getTotalScore() > 0
                        ? record.getScore() / paper.getTotalScore() : 0.0);
            }

            records.add(map);
        }

        return PageResult.of(records, pageResult.getTotal(), pageResult.getPages(), pageResult.getCurrent(), pageResult.getSize());
    }

    /**
     * 获取成绩详情
     */
    public Map<String, Object> getScoreDetail(Long examRecordId) {
        ExamRecord record = this.getById(examRecordId);
        if (record == null) {
            throw new BusinessException("考试记录不存在");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("examRecord", record);

        Paper paper = paperService.getById(record.getPaperId());
        result.put("paper", paper);

        LambdaQueryWrapper<AnswerRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerRecord::getExamRecordId, examRecordId);
        List<AnswerRecord> answerRecords = answerRecordMapper.selectList(wrapper);

        // 批量获取题目信息，避免 N+1
        Set<Long> questionIds = answerRecords.stream()
                .map(AnswerRecord::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> questionMap = questionIds.isEmpty()
                ? Collections.emptyMap()
                : questionService.listByIds(questionIds).stream()
                    .collect(Collectors.toMap(Question::getId, q -> q));

        // 批量获取试卷题目关联（每题在该试卷中的分值）
        LambdaQueryWrapper<PaperQuestion> pqWrapper = new LambdaQueryWrapper<>();
        pqWrapper.eq(PaperQuestion::getPaperId, record.getPaperId());
        List<PaperQuestion> paperQuestions = paperQuestionMapper.selectList(pqWrapper);
        Map<Long, Double> questionScoreMap = paperQuestions.stream()
                .collect(Collectors.toMap(PaperQuestion::getQuestionId, PaperQuestion::getScore));

        List<Map<String, Object>> answerDetails = new ArrayList<>();
        for (AnswerRecord ar : answerRecords) {
            Map<String, Object> detail = new HashMap<>();
            detail.put("id", ar.getId());
            detail.put("questionId", ar.getQuestionId());
            detail.put("userAnswer", ar.getUserAnswer());
            detail.put("isCorrect", ar.getIsCorrect());
            detail.put("score", ar.getScore());

            Question question = questionMap.get(ar.getQuestionId());
            if (question != null) {
                detail.put("content", question.getContent());
                detail.put("type", question.getType());
                detail.put("correctAnswer", question.getAnswer());
                detail.put("options", question.getOptions());
            }

            // 每道题在该试卷中的满分（供前端批改时限制输入上限）
            detail.put("questionScore", questionScoreMap.getOrDefault(ar.getQuestionId(), 0.0));

            answerDetails.add(detail);
        }

        result.put("answerRecords", answerDetails);
        return result;
    }

    /**
     * 教师端成绩统计（全部数据，不受分页影响）
     */
    public Map<String, Object> getTeacherScoreStats(Long paperId) {
        LambdaQueryWrapper<ExamRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExamRecord::getStatus, "GRADED");
        if (paperId != null) {
            wrapper.eq(ExamRecord::getPaperId, paperId);
        }
        List<ExamRecord> allRecords = this.list(wrapper);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalExams", allRecords.size());

        // 去重学生数
        long totalStudents = allRecords.stream()
                .map(ExamRecord::getStudentId)
                .distinct()
                .count();
        stats.put("totalStudents", totalStudents);

        // 平均分
        double avgScore = allRecords.stream()
                .mapToDouble(r -> r.getScore() != null ? r.getScore() : 0)
                .average()
                .orElse(0);
        stats.put("avgScore", Math.round(avgScore * 10.0) / 10.0);

        // 及格率（假设 60% 为及格线，需根据试卷总分判断）
        long passCount = allRecords.stream()
                .filter(r -> r.getScore() != null && r.getScore() > 0)
                .count();
        stats.put("passRate", allRecords.isEmpty() ? 0
                : Math.round((double) passCount / allRecords.size() * 100));

        return stats;
    }

    /**
     * 获取教师端成绩列表
     */
    public PageResult<Map<String, Object>> getTeacherScores(Integer page, Integer size, Long paperId, String keyword, String status) {
        LambdaQueryWrapper<ExamRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(ExamRecord::getStatus, "SUBMITTED", "GRADED");

        if (paperId != null) {
            wrapper.eq(ExamRecord::getPaperId, paperId);
        }

        if (status != null && !status.isEmpty()) {
            if ("pending".equals(status)) {
                wrapper.eq(ExamRecord::getStatus, "SUBMITTED");
            } else if ("graded".equals(status)) {
                wrapper.eq(ExamRecord::getStatus, "GRADED");
            }
        }

        wrapper.orderByDesc(ExamRecord::getSubmitTime);

        Page<ExamRecord> pageResult = this.page(new Page<>(page, size), wrapper);

        // 批量获取试卷信息，避免 N+1
        Set<Long> paperIds = pageResult.getRecords().stream()
                .map(ExamRecord::getPaperId)
                .collect(Collectors.toSet());
        Map<Long, Paper> paperMap = paperIds.isEmpty()
                ? Collections.emptyMap()
                : paperService.listByIds(paperIds).stream()
                    .collect(Collectors.toMap(Paper::getId, p -> p));

        // 批量获取学生信息
        Set<Long> studentIds = pageResult.getRecords().stream()
                .map(ExamRecord::getStudentId)
                .collect(Collectors.toSet());
        Map<Long, User> studentMap = studentIds.isEmpty()
                ? Collections.emptyMap()
                : userService.listByIds(studentIds).stream()
                    .collect(Collectors.toMap(User::getId, u -> u));

        List<Map<String, Object>> records = new ArrayList<>();
        for (ExamRecord record : pageResult.getRecords()) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", record.getId());
            map.put("score", record.getScore());
            map.put("submitTime", record.getSubmitTime());
            map.put("status", record.getStatus());
            map.put("isGraded", "GRADED".equals(record.getStatus()) ? 1 : 0);

            User student = studentMap.get(record.getStudentId());
            if (student != null) {
                map.put("studentName", student.getRealName());
            }

            Paper paper = paperMap.get(record.getPaperId());
            if (paper != null) {
                map.put("paperTitle", paper.getTitle());
                map.put("totalScore", paper.getTotalScore());
                map.put("scoreRate", paper.getTotalScore() != null && paper.getTotalScore() > 0
                        ? record.getScore() / paper.getTotalScore() : 0.0);
            }

            records.add(map);
        }

        return PageResult.of(records, pageResult.getTotal(), pageResult.getPages(), pageResult.getCurrent(), pageResult.getSize());
    }

    /**
     * 多选题答案排序（避免顺序导致误判）
     */
    private String sortAnswer(String answer) {
        if (answer == null || answer.isEmpty()) return "";
        return answer.toUpperCase().chars()
                .sorted()
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }

    /**
     * 检查考试是否超时，超时则自动交卷（供定时任务调用）
     */
    @Transactional
    public void autoSubmitIfTimedOut(ExamRecord record) {
        if (!"IN_PROGRESS".equals(record.getStatus())) return;
        if (record.getStartTime() == null) return;

        // 获取试卷时长
        Paper paper = paperService.getById(record.getPaperId());
        if (paper == null || paper.getDuration() == null) return;

        // 计算截止时间
        LocalDateTime deadline = record.getStartTime().plusMinutes(paper.getDuration());
        if (LocalDateTime.now().isAfter(deadline)) {
            // 考试超时，自动交卷
            record.setSubmitTime(LocalDateTime.now());
            record.setStatus("SUBMITTED");

            double totalScore = autoGrade(record);

            // 检查是否有主观题
            LambdaQueryWrapper<AnswerRecord> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(AnswerRecord::getExamRecordId, record.getId());
            List<AnswerRecord> answerRecords = answerRecordMapper.selectList(wrapper);

            Set<Long> questionIds = answerRecords.stream()
                    .map(AnswerRecord::getQuestionId)
                    .collect(java.util.stream.Collectors.toSet());
            Map<Long, Question> questionMap = questionIds.isEmpty()
                    ? java.util.Collections.emptyMap()
                    : questionService.listByIds(questionIds).stream()
                        .collect(java.util.stream.Collectors.toMap(Question::getId, q -> q));

            boolean hasSubjective = false;
            for (AnswerRecord ar : answerRecords) {
                Question question = questionMap.get(ar.getQuestionId());
                if (question != null && "SHORT_ANSWER".equals(question.getType())) {
                    hasSubjective = true;
                    break;
                }
            }

            if (!hasSubjective) {
                record.setScore(totalScore);
                record.setStatus("GRADED");
                record.setIsGraded(1);
            }

            this.updateById(record);
            saveWrongQuestions(record.getStudentId(), answerRecords);
        }
    }
}
