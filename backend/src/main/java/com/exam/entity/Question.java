package com.exam.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 题目实体类
 */
@Data
@TableName(value = "question", autoResultMap = true)
public class Question {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 题型：SINGLE-单选，MULTIPLE-多选，JUDGE-判断，FILL-填空，SHORT_ANSWER-简答
     */
    private String type;

    /**
     * 难度：EASY-简单，MEDIUM-中等，HARD-困难
     */
    private String difficulty;

    /**
     * 题干内容
     */
    private String content;

    /**
     * 选项（JSON格式）
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> options;

    /**
     * 正确答案
     */
    private String answer;

    /**
     * 解析
     */
    private String analysis;

    /**
     * 分值
     */
    private Double score;

    /**
     * 创建者ID
     */
    private Long creatorId;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
