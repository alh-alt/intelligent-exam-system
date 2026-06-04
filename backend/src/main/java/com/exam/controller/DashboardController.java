package com.exam.controller;

import com.exam.common.Result;
import com.exam.service.DashboardService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

@Api(tags = "Dashboard")
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/teacher")
    @PreAuthorize("hasRole('TEACHER')")
    @ApiOperation("教师 Dashboard 数据")
    public Result<Map<String, Object>> teacherDashboard(HttpServletRequest request) {
        Long teacherId = (Long) request.getAttribute("userId");
        return Result.success(dashboardService.getTeacherDashboard(teacherId));
    }

    @GetMapping("/student")
    @PreAuthorize("hasRole('STUDENT')")
    @ApiOperation("学生 Dashboard 数据")
    public Result<Map<String, Object>> studentDashboard(HttpServletRequest request) {
        Long studentId = (Long) request.getAttribute("userId");
        return Result.success(dashboardService.getStudentDashboard(studentId));
    }
}
