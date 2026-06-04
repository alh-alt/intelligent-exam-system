package com.exam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.exam.entity.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Dashboard 数据聚合服务
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final QuestionService questionService;
    private final PaperService paperService;
    private final CourseService courseService;
    private final ExamService examService;
    private final UserService userService;
    private final WrongQuestionService wrongQuestionService;

    // ==================== 教师端 Dashboard ====================

    public Map<String, Object> getTeacherDashboard(Long teacherId) {
        Map<String, Object> data = new LinkedHashMap<>();

        // 统计数据
        long totalQuestions = questionService.count();
        long myPapers = paperService.count(
                new LambdaQueryWrapper<Paper>().eq(Paper::getCreatorId, teacherId));
        long myCourses = courseService.count(
                new LambdaQueryWrapper<Course>().eq(Course::getTeacherId, teacherId));

        // 学生总数（选了该教师课程的学生去重）
        List<Course> courses = courseService.list(
                new LambdaQueryWrapper<Course>().eq(Course::getTeacherId, teacherId));
        Set<Long> studentIds = new HashSet<>();
        for (Course c : courses) {
            courseService.getCourseStudents(c.getId(), teacherId).forEach(s -> studentIds.add(s.getId()));
        }

        data.put("totalQuestions", totalQuestions);
        data.put("totalPapers", myPapers);
        data.put("totalCourses", myCourses);
        data.put("totalStudents", (long) studentIds.size());

        // 题型分布
        data.put("questionTypeStats", questionService.countByType());

        // 难度分布
        data.put("questionDifficultyStats", questionService.countByDifficulty());

        // 最近考试提交（最近 10 条）
        LambdaQueryWrapper<ExamRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExamRecord::getStatus, "GRADED");
        wrapper.orderByDesc(ExamRecord::getSubmitTime);
        wrapper.last("LIMIT 10");
        List<Map<String, Object>> recentExams = new ArrayList<>();
        for (ExamRecord r : examService.list(wrapper)) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", r.getId());
            item.put("score", r.getScore());
            item.put("submitTime", r.getSubmitTime());
            Paper p = paperService.getById(r.getPaperId());
            item.put("paperTitle", p != null ? p.getTitle() : "-");
            User u = userService.getById(r.getStudentId());
            item.put("studentName", u != null ? (u.getRealName() != null ? u.getRealName() : u.getUsername()) : "-");
            recentExams.add(item);
        }
        data.put("recentExams", recentExams);

        // 分数分布（0-59, 60-69, 70-79, 80-89, 90-100）
        Map<String, Long> scoreDist = new LinkedHashMap<>();
        scoreDist.put("0-59", 0L); scoreDist.put("60-69", 0L);
        scoreDist.put("70-79", 0L); scoreDist.put("80-89", 0L); scoreDist.put("90-100", 0L);
        List<ExamRecord> allGraded = examService.list(
                new LambdaQueryWrapper<ExamRecord>().eq(ExamRecord::getStatus, "GRADED"));
        for (ExamRecord r : allGraded) {
            if (r.getScore() == null) continue;
            Paper p = paperService.getById(r.getPaperId());
            if (p == null || p.getTotalScore() == null || p.getTotalScore() <= 0) continue;
            double rate = r.getScore() / p.getTotalScore() * 100;
            if (rate < 60) scoreDist.merge("0-59", 1L, Long::sum);
            else if (rate < 70) scoreDist.merge("60-69", 1L, Long::sum);
            else if (rate < 80) scoreDist.merge("70-79", 1L, Long::sum);
            else if (rate < 90) scoreDist.merge("80-89", 1L, Long::sum);
            else scoreDist.merge("90-100", 1L, Long::sum);
        }
        data.put("scoreDistribution", scoreDist);

        return data;
    }

    // ==================== 学生端 Dashboard ====================

    public Map<String, Object> getStudentDashboard(Long studentId) {
        Map<String, Object> data = new LinkedHashMap<>();

        // 课程数
        List<CourseEnrollment> enrollments = courseService.getStudentEnrollments(studentId);
        data.put("enrolledCourses", (long) enrollments.size());

        // 考试统计
        LambdaQueryWrapper<ExamRecord> gradedWrapper = new LambdaQueryWrapper<>();
        gradedWrapper.eq(ExamRecord::getStudentId, studentId);
        gradedWrapper.eq(ExamRecord::getStatus, "GRADED");
        long completedExams = examService.count(gradedWrapper);
        data.put("completedExams", completedExams);

        // 平均分
        List<ExamRecord> gradedList = examService.list(gradedWrapper);
        double avgScore = gradedList.stream()
                .filter(r -> r.getScore() != null)
                .mapToDouble(ExamRecord::getScore)
                .average().orElse(0);
        data.put("avgScore", Math.round(avgScore * 10) / 10.0);

        // 错题数
        int wrongCount = wrongQuestionService.getWrongCount(studentId);
        data.put("wrongQuestions", wrongCount);

        // 最近成绩（最近 5 条）
        LambdaQueryWrapper<ExamRecord> recentWrapper = new LambdaQueryWrapper<>();
        recentWrapper.eq(ExamRecord::getStudentId, studentId);
        recentWrapper.orderByDesc(ExamRecord::getSubmitTime);
        recentWrapper.last("LIMIT 5");
        List<Map<String, Object>> recentScores = new ArrayList<>();
        for (ExamRecord r : examService.list(recentWrapper)) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", r.getId());
            item.put("score", r.getScore());
            item.put("status", r.getStatus());
            item.put("submitTime", r.getSubmitTime());
            Paper p = paperService.getById(r.getPaperId());
            if (p != null) {
                item.put("paperTitle", p.getTitle());
                item.put("totalScore", p.getTotalScore());
            }
            recentScores.add(item);
        }
        data.put("recentScores", recentScores);

        // 错题题型分布
        List<WrongQuestion> wqs = wrongQuestionService.getByStudentId(studentId);
        Map<String, Long> wrongTypeDist = new LinkedHashMap<>();
        for (WrongQuestion wq : wqs) {
            Question q = questionService.getById(wq.getQuestionId());
            if (q != null) wrongTypeDist.merge(q.getType(), 1L, Long::sum);
        }
        data.put("wrongTypeDistribution", wrongTypeDist);

        return data;
    }
}
