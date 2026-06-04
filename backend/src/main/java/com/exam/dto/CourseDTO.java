package com.exam.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 课程DTO
 */
@Data
public class CourseDTO {

    /**
     * 课程名称
     */
    @NotBlank(message = "课程名称不能为空")
    private String name;

    /**
     * 课程描述
     */
    private String description;
}
