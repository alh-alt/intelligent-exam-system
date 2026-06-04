package com.exam.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 随机组卷DTO
 */
@Data
public class RandomPaperDTO {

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
     * 组卷规则
     */
    @NotNull(message = "请设置组卷规则")
    private List<RandomRule> rules;

    @Data
    public static class RandomRule {
        /**
         * 题型
         */
        @NotBlank(message = "题型不能为空")
        private String type;

        /**
         * 数量
         */
        @NotNull(message = "数量不能为空")
        private Integer count;

        /**
         * 每题分值
         */
        @NotNull(message = "分值不能为空")
        private Double score;
    }
}
