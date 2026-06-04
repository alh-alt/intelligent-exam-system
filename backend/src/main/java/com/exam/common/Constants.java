package com.exam.common;

/**
 * 常量定义
 */
public class Constants {

    // 角色
    public static final String ROLE_TEACHER = "TEACHER";
    public static final String ROLE_STUDENT = "STUDENT";

    // 试卷状态
    public static final String PAPER_DRAFT = "DRAFT";
    public static final String PAPER_PUBLISHED = "PUBLISHED";

    // 考试状态
    public static final String EXAM_NOT_STARTED = "NOT_STARTED";
    public static final String EXAM_IN_PROGRESS = "IN_PROGRESS";
    public static final String EXAM_SUBMITTED = "SUBMITTED";
    public static final String EXAM_GRADED = "GRADED";

    // 题目类型
    public static final String QUESTION_SINGLE = "SINGLE";
    public static final String QUESTION_MULTIPLE = "MULTIPLE";
    public static final String QUESTION_JUDGE = "JUDGE";
    public static final String QUESTION_FILL = "FILL";
    public static final String QUESTION_SHORT_ANSWER = "SHORT_ANSWER";

    // 难度
    public static final String DIFFICULTY_EASY = "EASY";
    public static final String DIFFICULTY_MEDIUM = "MEDIUM";
    public static final String DIFFICULTY_HARD = "HARD";

    // JWT相关
    public static final String TOKEN_HEADER = "Authorization";
    public static final String TOKEN_PREFIX = "Bearer ";

    // 用户状态
    public static final Integer USER_STATUS_NORMAL = 1;
    public static final Integer USER_STATUS_DISABLED = 0;
}
