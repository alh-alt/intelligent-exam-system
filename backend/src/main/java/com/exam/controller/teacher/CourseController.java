package com.exam.controller.teacher;

import com.exam.common.PageResult;
import com.exam.common.Result;
import com.exam.dto.CourseDTO;
import com.exam.entity.Course;
import com.exam.entity.User;
import com.exam.service.CourseService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.List;

/**
 * 课程管理控制器
 */
@Api(tags = "课程管理")
@Validated
@RestController
@RequestMapping("/api/courses")
@PreAuthorize("hasRole('TEACHER')")
public class CourseController {

    @Autowired
    private CourseService courseService;

    /**
     * 获取课程列表
     */
    @ApiOperation("获取课程列表")
    @GetMapping
    public Result<PageResult<Course>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String keyword,
            HttpServletRequest request) {
        Long teacherId = (Long) request.getAttribute("userId");
        PageResult<Course> result = courseService.getPage(page, size, teacherId, keyword);
        return Result.success(result);
    }

    /**
     * 获取课程详情
     */
    @ApiOperation("获取课程详情")
    @GetMapping("/{id}")
    public Result<Course> detail(@PathVariable Long id, HttpServletRequest request) {
        Long teacherId = (Long) request.getAttribute("userId");
        Course course = courseService.getById(id);
        if (course == null) {
            return Result.error("课程不存在");
        }
        if (!course.getTeacherId().equals(teacherId)) {
            return Result.error(403, "无权查看此课程");
        }
        return Result.success(course);
    }

    /**
     * 创建课程
     */
    @ApiOperation("创建课程")
    @PostMapping
    public Result<Course> create(@RequestBody @Valid CourseDTO dto, HttpServletRequest request) {
        Long teacherId = (Long) request.getAttribute("userId");
        Course course = courseService.createCourse(dto, teacherId);
        return Result.success("创建成功", course);
    }

    /**
     * 更新课程
     */
    @ApiOperation("更新课程")
    @PutMapping("/{id}")
    public Result<Course> update(@PathVariable Long id, @RequestBody @Valid CourseDTO dto,
                                  HttpServletRequest request) {
        Long teacherId = (Long) request.getAttribute("userId");
        Course course = courseService.updateCourse(id, dto, teacherId);
        return Result.success("更新成功", course);
    }

    /**
     * 删除课程
     */
    @ApiOperation("删除课程")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        Long teacherId = (Long) request.getAttribute("userId");
        courseService.deleteCourse(id, teacherId);
        return Result.success("删除成功", null);
    }

    /**
     * 获取课程学生列表
     */
    @ApiOperation("获取课程学生列表")
    @GetMapping("/{id}/students")
    public Result<List<User>> getStudents(@PathVariable Long id, HttpServletRequest request) {
        Long teacherId = (Long) request.getAttribute("userId");
        List<User> students = courseService.getCourseStudents(id, teacherId);
        return Result.success(students);
    }

    /**
     * 添加课程学生
     */
    @ApiOperation("添加课程学生")
    @PostMapping("/{id}/students")
    public Result<Void> addStudents(
            @PathVariable Long id,
            @RequestBody List<Long> studentIds,
            HttpServletRequest request) {
        Long teacherId = (Long) request.getAttribute("userId");
        courseService.addCourseStudents(id, studentIds, teacherId);
        return Result.success("添加成功", null);
    }

    /**
     * 移除课程学生
     */
    @ApiOperation("移除课程学生")
    @DeleteMapping("/{courseId}/students/{studentId}")
    public Result<Void> removeStudent(
            @PathVariable Long courseId,
            @PathVariable Long studentId,
            HttpServletRequest request) {
        Long teacherId = (Long) request.getAttribute("userId");
        courseService.removeCourseStudent(courseId, studentId, teacherId);
        return Result.success("移除成功", null);
    }
}
