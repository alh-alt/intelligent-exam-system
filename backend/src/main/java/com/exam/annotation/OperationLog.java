package com.exam.annotation;

import java.lang.annotation.*;

/**
 * 操作日志注解
 * 标记在 Controller 方法上，AOP 自动记录操作日志
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperationLog {

    /** 操作模块（如：题库管理、试卷管理、考试管理） */
    String module();

    /** 操作类型（如：创建题目、删除试卷、交卷） */
    String operation();
}
