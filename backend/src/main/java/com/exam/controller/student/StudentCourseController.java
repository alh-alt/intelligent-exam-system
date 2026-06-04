package com.exam.controller.student;

import com.exam.common.Result;
import com.exam.entity.Course;
import com.exam.entity.CourseEnrollment;
import com.exam.service.CourseService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 学生课程控制器
 */
@Api(tags = "学生课程")
@Validated
@RestController
@RequestMapping("/api/student/courses")
@PreAuthorize("hasRole('STUDENT')")
public class StudentCourseController {

    @Autowired
    private CourseService courseService;

    /**
     * 获取学生课程列表
     */
    @ApiOperation("获取学生课程列表")
    @GetMapping
    public Result<List<Map<String, Object>>> getMyCourses(HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");

        // 通过 CourseService 查询（不再直接注入 Mapper）
        List<CourseEnrollment> enrollments = courseService.getStudentEnrollments(studentId);

        // 批量获取课程信息，避免 N+1
        Set<Long> courseIds = enrollments.stream()
                .map(CourseEnrollment::getCourseId)
                .collect(Collectors.toSet());
        Map<Long, Course> courseMap = courseIds.isEmpty()
                ? Collections.emptyMap()
                : courseService.listByIds(courseIds).stream()
                    .collect(Collectors.toMap(Course::getId, c -> c));

        List<Map<String, Object>> result = new ArrayList<>();
        for (CourseEnrollment enrollment : enrollments) {
            Course course = courseMap.get(enrollment.getCourseId());
            if (course != null) {
                Map<String, Object> map = new HashMap<>();
                map.put("id", course.getId());
                map.put("name", course.getName());
                map.put("description", course.getDescription());
                map.put("enrolledAt", enrollment.getEnrolledAt());
                result.add(map);
            }
        }

        return Result.success(result);
    }
}
