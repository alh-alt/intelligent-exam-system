package com.exam.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 试卷DTO
 */
@Data
public class PaperDTO {

    /**
     * 试卷标题
     */
    @NotBlank(message = "试卷标题不能为空")
    private String title;

    /**
     * 考试时长（分钟）
     */
    @NotNull(message = "考试时长不能为空")
    private Integer duration;

    /**
     * 题目ID列表
     */
    @NotNull(message = "请选择题目")
    private List<Long> questionIds;

    /**
     * 每题分值
     */
    @NotNull(message = "请设置每题分值")
    private List<Double> scores;
}
