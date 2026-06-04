-- ================================================
-- 智能在线考试系统 数据库初始化脚本 (Flyway)
-- ================================================

-- ================================================
-- 用户表
-- ================================================
CREATE TABLE IF NOT EXISTS `user` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    `username` VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名',
    `password` VARCHAR(255) NOT NULL COMMENT '密码',
    `real_name` VARCHAR(50) COMMENT '真实姓名',
    `role` ENUM('TEACHER', 'STUDENT') NOT NULL COMMENT '角色',
    `avatar` VARCHAR(255) COMMENT '头像',
    `email` VARCHAR(100) COMMENT '邮箱',
    `phone` VARCHAR(20) COMMENT '手机号',
    `status` TINYINT DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX `idx_role` (`role`),
    INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- ================================================
-- 题目表
-- ================================================
CREATE TABLE IF NOT EXISTS `question` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '题目ID',
    `type` ENUM('SINGLE', 'MULTIPLE', 'JUDGE', 'FILL', 'SHORT_ANSWER') NOT NULL COMMENT '题型',
    `difficulty` ENUM('EASY', 'MEDIUM', 'HARD') NOT NULL COMMENT '难度',
    `content` TEXT NOT NULL COMMENT '题干内容',
    `options` JSON COMMENT '选项（JSON格式）',
    `answer` TEXT NOT NULL COMMENT '正确答案',
    `analysis` TEXT COMMENT '解析',
    `score` DECIMAL(5,2) DEFAULT 0 COMMENT '分值',
    `creator_id` BIGINT NOT NULL COMMENT '创建者ID',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX `idx_type` (`type`),
    INDEX `idx_difficulty` (`difficulty`),
    INDEX `idx_creator_id` (`creator_id`),
    FOREIGN KEY (`creator_id`) REFERENCES `user`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='题目表';

-- ================================================
-- 试卷表
-- ================================================
CREATE TABLE IF NOT EXISTS `paper` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '试卷ID',
    `title` VARCHAR(200) NOT NULL COMMENT '试卷标题',
    `total_score` DECIMAL(5,2) NOT NULL COMMENT '总分',
    `duration` INT NOT NULL COMMENT '考试时长（分钟）',
    `status` ENUM('DRAFT', 'PUBLISHED') DEFAULT 'DRAFT' COMMENT '状态',
    `creator_id` BIGINT NOT NULL COMMENT '创建者ID',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX `idx_status` (`status`),
    INDEX `idx_creator_id` (`creator_id`),
    FOREIGN KEY (`creator_id`) REFERENCES `user`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='试卷表';

-- ================================================
-- 试卷题目关联表
-- ================================================
CREATE TABLE IF NOT EXISTS `paper_question` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'ID',
    `paper_id` BIGINT NOT NULL COMMENT '试卷ID',
    `question_id` BIGINT NOT NULL COMMENT '题目ID',
    `score` DECIMAL(5,2) NOT NULL COMMENT '分值',
    `sort_order` INT DEFAULT 0 COMMENT '排序',
    INDEX `idx_paper_id` (`paper_id`),
    INDEX `idx_question_id` (`question_id`),
    FOREIGN KEY (`paper_id`) REFERENCES `paper`(`id`),
    FOREIGN KEY (`question_id`) REFERENCES `question`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='试卷题目关联表';

-- ================================================
-- 课程表
-- ================================================
CREATE TABLE IF NOT EXISTS `course` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '课程ID',
    `name` VARCHAR(100) NOT NULL COMMENT '课程名称',
    `description` TEXT COMMENT '课程描述',
    `teacher_id` BIGINT NOT NULL COMMENT '教师ID',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX `idx_teacher_id` (`teacher_id`),
    FOREIGN KEY (`teacher_id`) REFERENCES `user`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='课程表';

-- ================================================
-- 课程注册表
-- ================================================
CREATE TABLE IF NOT EXISTS `course_enrollment` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'ID',
    `course_id` BIGINT NOT NULL COMMENT '课程ID',
    `student_id` BIGINT NOT NULL COMMENT '学生ID',
    `enrolled_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
    UNIQUE KEY `uk_course_student` (`course_id`, `student_id`),
    INDEX `idx_course_id` (`course_id`),
    INDEX `idx_student_id` (`student_id`),
    FOREIGN KEY (`course_id`) REFERENCES `course`(`id`),
    FOREIGN KEY (`student_id`) REFERENCES `user`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='课程注册表';

-- ================================================
-- 考试记录表
-- ================================================
CREATE TABLE IF NOT EXISTS `exam_record` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '考试记录ID',
    `student_id` BIGINT NOT NULL COMMENT '学生ID',
    `paper_id` BIGINT NOT NULL COMMENT '试卷ID',
    `course_id` BIGINT COMMENT '课程ID',
    `start_time` DATETIME COMMENT '开始时间',
    `submit_time` DATETIME COMMENT '提交时间',
    `score` DECIMAL(5,2) COMMENT '得分',
    `status` ENUM('NOT_STARTED', 'IN_PROGRESS', 'SUBMITTED', 'GRADED') DEFAULT 'NOT_STARTED' COMMENT '状态',
    `is_graded` TINYINT DEFAULT 0 COMMENT '是否已批改',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX `idx_student_id` (`student_id`),
    INDEX `idx_paper_id` (`paper_id`),
    INDEX `idx_course_id` (`course_id`),
    INDEX `idx_status` (`status`),
    FOREIGN KEY (`student_id`) REFERENCES `user`(`id`),
    FOREIGN KEY (`paper_id`) REFERENCES `paper`(`id`),
    FOREIGN KEY (`course_id`) REFERENCES `course`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='考试记录表';

-- ================================================
-- 答题记录表
-- ================================================
CREATE TABLE IF NOT EXISTS `answer_record` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '答题记录ID',
    `exam_record_id` BIGINT NOT NULL COMMENT '考试记录ID',
    `question_id` BIGINT NOT NULL COMMENT '题目ID',
    `user_answer` TEXT COMMENT '用户答案',
    `is_correct` TINYINT COMMENT '是否正确',
    `score` DECIMAL(5,2) COMMENT '得分',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX `idx_exam_record_id` (`exam_record_id`),
    INDEX `idx_question_id` (`question_id`),
    FOREIGN KEY (`exam_record_id`) REFERENCES `exam_record`(`id`),
    FOREIGN KEY (`question_id`) REFERENCES `question`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='答题记录表';

-- ================================================
-- 错题表
-- ================================================
CREATE TABLE IF NOT EXISTS `wrong_question` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'ID',
    `student_id` BIGINT NOT NULL COMMENT '学生ID',
    `question_id` BIGINT NOT NULL COMMENT '题目ID',
    `wrong_count` INT DEFAULT 1 COMMENT '错误次数',
    `last_wrong_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '最后错误时间',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    UNIQUE KEY `uk_student_question` (`student_id`, `question_id`),
    INDEX `idx_student_id` (`student_id`),
    INDEX `idx_question_id` (`question_id`),
    FOREIGN KEY (`student_id`) REFERENCES `user`(`id`),
    FOREIGN KEY (`question_id`) REFERENCES `question`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='错题表';

-- ================================================
-- 操作日志表（AOP审计）
-- ================================================
CREATE TABLE IF NOT EXISTS `operation_log` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '日志ID',
    `user_id` BIGINT COMMENT '操作用户ID',
    `username` VARCHAR(50) COMMENT '操作用户名',
    `role` VARCHAR(20) COMMENT '用户角色',
    `module` VARCHAR(50) COMMENT '操作模块',
    `operation` VARCHAR(50) COMMENT '操作类型',
    `method` VARCHAR(200) COMMENT '请求方法',
    `request_uri` VARCHAR(500) COMMENT '请求URI',
    `request_method` VARCHAR(10) COMMENT 'HTTP方法',
    `params` TEXT COMMENT '请求参数',
    `result_code` INT COMMENT '响应状态码',
    `error_msg` TEXT COMMENT '错误信息',
    `cost_time` BIGINT COMMENT '耗时(ms)',
    `ip` VARCHAR(50) COMMENT '客户端IP',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_created_at` (`created_at`),
    INDEX `idx_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作日志表';

-- ================================================
-- 初始数据
-- ================================================

-- 插入测试用户（BCrypt加密，密码均为123456）
INSERT INTO `user` (`username`, `password`, `real_name`, `role`, `status`) VALUES
('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '管理员', 'TEACHER', 1),
('teacher1', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '张老师', 'TEACHER', 1),
('student1', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '李明', 'STUDENT', 1),
('student2', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '王华', 'STUDENT', 1);

-- 插入测试题目
INSERT INTO `question` (`type`, `difficulty`, `content`, `options`, `answer`, `analysis`, `score`, `creator_id`) VALUES
('SINGLE', 'EASY', 'Java中哪个关键字用于定义类？', '["A. interface", "B. class", "C. struct", "D. type"]', 'B', 'class是Java中定义类的关键字', 5.0, 1),
('SINGLE', 'EASY', '以下哪个不是Java的基本数据类型？', '["A. int", "B. boolean", "C. String", "D. double"]', 'C', 'String是引用类型，不是基本数据类型', 5.0, 1),
('MULTIPLE', 'MEDIUM', '以下哪些是面向对象的特性？', '["A. 封装", "B. 继承", "C. 多态", "D. 递归"]', 'ABC', '封装、继承、多态是面向对象的三大特性', 10.0, 1),
('JUDGE', 'EASY', 'Java支持多继承。', null, '错误', 'Java只支持单继承，但可以实现多个接口', 5.0, 1),
('FILL', 'MEDIUM', 'Java中用于输出信息到控制台的方法是____。', null, 'System.out.println()', null, 5.0, 1);
