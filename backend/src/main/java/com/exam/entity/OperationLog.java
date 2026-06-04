package com.exam.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志实体（AOP 审计）
 */
@Data
@TableName("operation_log")
public class OperationLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 操作用户ID */
    private Long userId;

    /** 操作用户名 */
    private String username;

    /** 用户角色 */
    private String role;

    /** 操作模块 */
    private String module;

    /** 操作类型 */
    private String operation;

    /** 请求方法 */
    private String method;

    /** 请求URI */
    private String requestUri;

    /** HTTP方法 */
    private String requestMethod;

    /** 请求参数 */
    private String params;

    /** 响应状态码 */
    private Integer resultCode;

    /** 错误信息 */
    private String errorMsg;

    /** 耗时(ms) */
    private Long costTime;

    /** 客户端IP */
    private String ip;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
