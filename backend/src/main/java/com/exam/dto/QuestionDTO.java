package com.exam.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 题目DTO
 */
@Data
public class QuestionDTO {

    /**
     * 题型：SINGLE-单选，MULTIPLE-多选，JUDGE-判断，FILL-填空，SHORT_ANSWER-简答
     */
    @NotBlank(message = "题型不能为空")
    private String type;

    /**
     * 难度：EASY-简单，MEDIUM-中等，HARD-困难
     */
    @NotBlank(message = "难度不能为空")
    private String difficulty;

    /**
     * 题干内容
     */
    @NotBlank(message = "题干内容不能为空")
    private String content;

    /**
     * 选项（JSON格式）
     */
    private List<String> options;

    /**
     * 正确答案
     */
    @NotBlank(message = "正确答案不能为空")
    private String answer;

    /**
     * 解析
     */
    private String analysis;

    /**
     * 分值
     */
    @NotNull(message = "分值不能为空")
    private Double score;
}
