package com.exam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.exam.dto.CourseDTO;
import com.exam.entity.Course;
import com.exam.entity.CourseEnrollment;
import com.exam.entity.User;
import com.exam.exception.BusinessException;
import com.exam.mapper.CourseMapper;
import com.exam.mapper.CourseEnrollmentMapper;
import com.exam.common.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 课程服务
 */
@Service
public class CourseService extends ServiceImpl<CourseMapper, Course> {

    @Autowired
    private CourseEnrollmentMapper enrollmentMapper;

    @Autowired
    private UserService userService;

    /**
     * 分页查询课程
     */
    public PageResult<Course> getPage(Integer page, Integer size, Long teacherId, String keyword) {
        LambdaQueryWrapper<Course> wrapper = new LambdaQueryWrapper<>();

        if (teacherId != null) {
            wrapper.eq(Course::getTeacherId, teacherId);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Course::getName, keyword);
        }

        wrapper.orderByDesc(Course::getCreatedAt);

        Page<Course> pageResult = this.page(new Page<>(page, size), wrapper);

        return PageResult.of(
                pageResult.getRecords(),
                pageResult.getTotal(),
                pageResult.getPages(),
                pageResult.getCurrent(),
                pageResult.getSize()
        );
    }

    /**
     * 创建课程
     */
    public Course createCourse(CourseDTO dto, Long teacherId) {
        Course course = new Course();
        course.setName(dto.getName());
        course.setDescription(dto.getDescription());
        course.setTeacherId(teacherId);

        this.save(course);
        return course;
    }

    /**
     * 更新课程（需校验所有权）
     */
    public Course updateCourse(Long id, CourseDTO dto, Long teacherId) {
        Course course = this.getById(id);
        if (course == null) {
            throw new BusinessException("课程不存在");
        }
        if (!course.getTeacherId().equals(teacherId)) {
            throw new BusinessException(403, "无权修改此课程");
        }

        course.setName(dto.getName());
        course.setDescription(dto.getDescription());

        this.updateById(course);
        return course;
    }

    /**
     * 删除课程（需校验所有权）
     */
    @Transactional
    public void deleteCourse(Long id, Long teacherId) {
        Course course = this.getById(id);
        if (course == null) {
            throw new BusinessException("课程不存在");
        }
        if (!course.getTeacherId().equals(teacherId)) {
            throw new BusinessException(403, "无权删除此课程");
        }

        // 删除注册关系
        LambdaQueryWrapper<CourseEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CourseEnrollment::getCourseId, id);
        enrollmentMapper.delete(wrapper);

        // 删除课程
        this.removeById(id);
    }

    /**
     * 获取学生注册的课程列表
     */
    public List<CourseEnrollment> getStudentEnrollments(Long studentId) {
        LambdaQueryWrapper<CourseEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CourseEnrollment::getStudentId, studentId);
        return enrollmentMapper.selectList(wrapper);
    }

    /**
     * 获取课程学生列表（需校验所有权）
     */
    public List<User> getCourseStudents(Long courseId, Long teacherId) {
        Course course = this.getById(courseId);
        if (course == null) {
            throw new BusinessException("课程不存在");
        }
        if (!course.getTeacherId().equals(teacherId)) {
            throw new BusinessException(403, "无权查看此课程");
        }

        LambdaQueryWrapper<CourseEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CourseEnrollment::getCourseId, courseId);
        List<CourseEnrollment> enrollments = enrollmentMapper.selectList(wrapper);

        if (enrollments.isEmpty()) {
            return List.of();
        }

        List<Long> studentIds = enrollments.stream()
                .map(CourseEnrollment::getStudentId)
                .collect(Collectors.toList());

        return userService.listByIds(studentIds);
    }

    /**
     * 添加课程学生（需校验所有权）
     */
    @Transactional
    public void addCourseStudents(Long courseId, List<Long> studentIds, Long teacherId) {
        Course course = this.getById(courseId);
        if (course == null) {
            throw new BusinessException("课程不存在");
        }
        if (!course.getTeacherId().equals(teacherId)) {
            throw new BusinessException(403, "无权管理此课程");
        }

        for (Long studentId : studentIds) {
            // 检查是否已注册
            LambdaQueryWrapper<CourseEnrollment> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(CourseEnrollment::getCourseId, courseId);
            wrapper.eq(CourseEnrollment::getStudentId, studentId);
            Long count = enrollmentMapper.selectCount(wrapper);

            if (count == 0) {
                CourseEnrollment enrollment = new CourseEnrollment();
                enrollment.setCourseId(courseId);
                enrollment.setStudentId(studentId);
                enrollment.setEnrolledAt(LocalDateTime.now());
                enrollmentMapper.insert(enrollment);
            }
        }
    }

    /**
     * 移除课程学生（需校验所有权）
     */
    public void removeCourseStudent(Long courseId, Long studentId, Long teacherId) {
        Course course = this.getById(courseId);
        if (course == null) {
            throw new BusinessException("课程不存在");
        }
        if (!course.getTeacherId().equals(teacherId)) {
            throw new BusinessException(403, "无权管理此课程");
        }

        LambdaQueryWrapper<CourseEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CourseEnrollment::getCourseId, courseId);
        wrapper.eq(CourseEnrollment::getStudentId, studentId);
        enrollmentMapper.delete(wrapper);
    }
}
