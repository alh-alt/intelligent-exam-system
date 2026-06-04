# 基于Spring Boot+Vue+DeepSeekAI的智能在线考试系统

## 开发计划文档

---

## 一、项目概述

### 1.1 项目定位

一个完整的在线考试系统，覆盖教师端后台管理、学生端考试答题、题库管理、智能组卷、课程管理、成绩统计、错题复盘、PDF报告导出和AI学习助手等核心功能。

### 1.2 核心业务链路

```
出题 → 组卷 → 发放 → 答题 → 保存 → 交卷 → 批改 → 统计 → 复盘
```

### 1.3 角色权限

- **教师端**：题库管理、试卷管理、课程管理、成绩管理、PDF报告
- **学生端**：课程学习、在线答题、成绩查看、学习分析、错题本、AI助手

---

## 二、技术选型

| 层级 | 技术栈 | 说明 |
|------|--------|------|
| **后端框架** | Spring Boot 2.7 | RESTful API服务 |
| **数据库** | MySQL 8.0 | 主数据存储 |
| **ORM** | MyBatis-Plus | 数据访问层 |
| **前端框架** | Vue 3 + Vite | 前端工程化 |
| **状态管理** | Pinia | 轻量级状态管理 |
| **UI组件库** | Element Plus | 企业级UI组件 |
| **图表** | ECharts | 数据可视化 |
| **HTTP客户端** | Axios | 前后端通信 |
| **API文档** | Knife4j | 接口文档 |
| **PDF生成** | iText (后端) + jsPDF (前端) | 报告导出 |
| **AI集成** | DeepSeek API | 智能助手 |
| **安全认证** | BCrypt + JWT | 密码加密与Token认证 |
| **构建工具** | Maven + Vite | 后端/前端构建 |
| **部署** | Docker + Nginx | 容器化部署 |

---

## 三、UI设计规范（简洁美观）

### 3.1 设计理念

**核心原则**：克制、留白、呼吸感

- **视觉层次清晰**：通过字号、字重、色彩建立清晰的信息层级
- **大量留白**：给内容足够的呼吸空间，避免视觉拥挤
- **统一的间距系统**：4px为基础单位，使用4/8/12/16/24/32/48的间距
- **克制的色彩**：主色不超过3种，强调色点缀

### 3.2 色彩规范

#### 主色调（教师端 - 专业稳重）

```css
:root {
  /* 主色 - 深蓝色系 */
  --primary-50: #eff6ff;
  --primary-100: #dbeafe;
  --primary-200: #bfdbfe;
  --primary-300: #93c5fd;
  --primary-400: #60a5fa;
  --primary-500: #3b82f6;  /* 主色 */
  --primary-600: #2563eb;
  --primary-700: #1d4ed8;
  
  /* 中性色 */
  --gray-50: #f9fafb;
  --gray-100: #f3f4f6;
  --gray-200: #e5e7eb;
  --gray-300: #d1d5db;
  --gray-400: #9ca3af;
  --gray-500: #6b7280;
  --gray-600: #4b5563;
  --gray-700: #374151;
  --gray-800: #1f2937;
  --gray-900: #111827;
  
  /* 语义色 */
  --success: #10b981;
  --warning: #f59e0b;
  --danger: #ef4444;
  --info: #3b82f6;
}
```

#### 学生端（活力清新）

```css
:root {
  /* 主色 - 青绿色系 */
  --primary-500: #06b6d4;  /* 主色 */
  --primary-600: #0891b2;
  
  /* 辅助色 */
  --accent-500: #8b5cf6;  /* 紫色点缀 */
}
```

### 3.3 字体规范

```css
/* 字体选择 - 避免使用Inter等AI常用字体 */
@import url('https://fonts.googleapis.com/css2?family=Noto+Sans+SC:wght@300;400;500;700&family=DM+Sans:wght@400;500;700&display=swap');

:root {
  /* 中文标题字体 */
  --font-title: 'Noto Sans SC', sans-serif;
  /* 正文字体 */
  --font-body: 'DM Sans', 'Noto Sans SC', sans-serif;
  
  /* 字号系统 */
  --text-xs: 12px;
  --text-sm: 14px;
  --text-base: 16px;
  --text-lg: 18px;
  --text-xl: 20px;
  --text-2xl: 24px;
  --text-3xl: 30px;
  --text-4xl: 36px;
}
```

### 3.4 间距与圆角

```css
:root {
  /* 间距系统 - 4px基础 */
  --space-1: 4px;
  --space-2: 8px;
  --space-3: 12px;
  --space-4: 16px;
  --space-5: 20px;
  --space-6: 24px;
  --space-8: 32px;
  --space-10: 40px;
  --space-12: 48px;
  
  /* 圆角 */
  --radius-sm: 4px;
  --radius-md: 8px;
  --radius-lg: 12px;
  --radius-xl: 16px;
  --radius-full: 9999px;
  
  /* 阴影 */
  --shadow-sm: 0 1px 2px rgba(0, 0, 0, 0.05);
  --shadow-md: 0 4px 6px -1px rgba(0, 0, 0, 0.1);
  --shadow-lg: 0 10px 15px -3px rgba(0, 0, 0, 0.1);
}
```

### 3.5 组件设计要点

#### 卡片组件

```css
.card {
  background: white;
  border-radius: var(--radius-lg);
  padding: var(--space-6);
  box-shadow: var(--shadow-sm);
  border: 1px solid var(--gray-100);
  transition: all 0.2s ease;
}

.card:hover {
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}
```

#### 按钮设计

```css
/* 主要按钮 */
.btn-primary {
  background: var(--primary-500);
  color: white;
  padding: var(--space-3) var(--space-6);
  border-radius: var(--radius-md);
  font-weight: 500;
  transition: all 0.2s ease;
}

.btn-primary:hover {
  background: var(--primary-600);
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(59, 130, 246, 0.3);
}

/* 次要按钮 */
.btn-secondary {
  background: transparent;
  color: var(--gray-600);
  border: 1px solid var(--gray-200);
}
```

### 3.6 页面布局模板

#### 教师端布局

```
┌─────────────────────────────────────────────────────────────┐
│  Logo    导航菜单                           用户信息  退出  │
├────────┬────────────────────────────────────────────────────┤
│        │  面包屑                                             │
│  侧边  │────────────────────────────────────────────────────│
│  导航  │                                                     │
│        │  页面标题                                           │
│  ┌──┐  │────────────────────────────────────────────────────│
│  │题│  │                                                     │
│  │库│  │  内容区域                                           │
│  │管│  │  ┌─────────┐ ┌─────────┐ ┌─────────┐              │
│  │理│  │  │  统计   │ │  统计   │ │  统计   │              │
│  └──┘  │  │  卡片   │ │  卡片   │ │  卡片   │              │
│  ┌──┐  │  └─────────┘ └─────────┘ └─────────┘              │
│  │试│  │                                                     │
│  │卷│  │  ┌─────────────────────────────────────────────┐  │
│  │管│  │  │                                             │  │
│  │理│  │  │  数据表格 / 表单内容                        │  │
│  └──┘  │  │                                             │  │
│  ...   │  └─────────────────────────────────────────────┘  │
└────────┴────────────────────────────────────────────────────┘
```

#### 学生端布局

```
┌─────────────────────────────────────────────────────────────┐
│  Logo    我的课程    在线考试    我的成绩         用户信息   │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  欢迎语 / 快捷入口                                          │
│  ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐          │
│  │ 已完成  │ │ 平均分  │ │ 错题数  │ │ 待考试  │          │
│  │   12    │ │   85    │ │   23    │ │    3    │          │
│  └─────────┘ └─────────┘ └─────────┘ └─────────┘          │
│                                                             │
│  ─────────────────────────────────────────────────────────  │
│                                                             │
│  进行中的考试                                               │
│  ┌─────────────────────────────────────────────────────┐   │
│  │  期中考试  │  进行中  │  剩余 45:32  │  继续答题 → │   │
│  └─────────────────────────────────────────────────────┘   │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

### 3.7 动效规范

```css
/* 页面切换动画 */
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease;
}

/* 列表项动画 */
.list-enter-active,
.list-leave-active {
  transition: all 0.3s ease;
}

.list-enter-from,
.list-leave-to {
  opacity: 0;
  transform: translateY(10px);
}
```

### 3.8 响应式设计

```css
/* 移动端适配 */
@media (max-width: 768px) {
  .sidebar {
    display: none;
  }
  
  .content {
    padding: var(--space-4);
  }
  
  .stat-card {
    grid-template-columns: repeat(2, 1fr);
  }
}
```

---

## 四、系统架构设计

### 4.1 项目目录结构

```
online-exam-system/
├── backend/                          # 后端Spring Boot项目
│   ├── src/main/java/com/exam/
│   │   ├── config/                   # 配置类
│   │   │   ├── CorsConfig.java       # 跨域配置
│   │   │   ├── JwtConfig.java        # JWT配置
│   │   │   ├── MyBatisPlusConfig.java
│   │   │   └── Knife4jConfig.java
│   │   ├── controller/               # 控制器
│   │   │   ├── auth/                 # 认证相关
│   │   │   ├── teacher/              # 教师端接口
│   │   │   └── student/              # 学生端接口
│   │   ├── service/                  # 业务逻辑层
│   │   ├── mapper/                   # 数据访问层
│   │   ├── entity/                   # 实体类
│   │   ├── dto/                      # 数据传输对象
│   │   ├── vo/                       # 视图对象
│   │   ├── common/                   # 公共模块
│   │   │   ├── Result.java           # 统一响应
│   │   │   ├── PageResult.java       # 分页响应
│   │   │   └── Constants.java        # 常量定义
│   │   ├── exception/                # 异常处理
│   │   ├── interceptor/              # 拦截器
│   │   └── util/                     # 工具类
│   ├── src/main/resources/
│   │   ├── mapper/                   # MyBatis XML
│   │   └── application.yml
│   └── pom.xml
│
├── frontend/                         # 前端Vue项目
│   ├── src/
│   │   ├── api/                      # API接口定义
│   │   ├── assets/                   # 静态资源
│   │   │   └── styles/               # 全局样式
│   │   │       ├── variables.css     # CSS变量
│   │   │       ├── global.css        # 全局样式
│   │   │       └── element.css       # Element Plus覆盖
│   │   ├── components/               # 公共组件
│   │   ├── layout/                   # 布局组件
│   │   ├── router/                   # 路由配置
│   │   ├── store/                    # Pinia状态
│   │   ├── views/                    # 页面视图
│   │   │   ├── auth/                 # 登录页
│   │   │   ├── teacher/              # 教师端页面
│   │   │   └── student/              # 学生端页面
│   │   ├── utils/                    # 工具函数
│   │   └── App.vue
│   ├── package.json
│   └── vite.config.js
│
└── docs/                             # 项目文档
    ├── api/                          # 接口文档
    └── database/                     # 数据库设计
```

### 4.2 系统架构图

```
┌─────────────────────────────────────────────────────────────┐
│                      用户层 (Browser)                        │
├─────────────────────────────────────────────────────────────┤
│  Vue 3 + Element Plus + ECharts + Pinia + Vue Router        │
├─────────────────────────────────────────────────────────────┤
│                      前端应用层                              │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐       │
│  │ 登录模块 │ │ 教师模块 │ │ 学生模块 │ │ AI助手  │       │
│  └──────────┘ └──────────┘ └──────────┘ └──────────┘       │
├─────────────────────────────────────────────────────────────┤
│                    Axios HTTP 客户端                         │
├─────────────────────────────────────────────────────────────┤
│                      后端服务层 (Spring Boot)                 │
│  ┌──────────────────────────────────────────────────────┐   │
│  │                    Controller 层                       │   │
│  │  AuthController │ TeacherController │ StudentController│   │
│  └──────────────────────────────────────────────────────┘   │
│  ┌──────────────────────────────────────────────────────┐   │
│  │                    Service 层                         │   │
│  │  UserService │ QuestionService │ PaperService │ ...  │   │
│  └──────────────────────────────────────────────────────┘   │
│  ┌──────────────────────────────────────────────────────┐   │
│  │                    Mapper 层 (MyBatis-Plus)           │   │
│  └──────────────────────────────────────────────────────┘   │
├─────────────────────────────────────────────────────────────┤
│                      数据持久层                              │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐       │
│  │  MySQL   │ │  Redis   │ │ DeepSeek │ │ iText    │       │
│  │  数据库  │ │  缓存    │ │   API    │ │ PDF生成  │       │
│  └──────────┘ └──────────┘ └──────────┘ └──────────┘       │
└─────────────────────────────────────────────────────────────┘
```

---

## 五、数据库设计

### 5.1 核心表结构

#### 用户表 (user)

```sql
CREATE TABLE user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    real_name VARCHAR(50),
    role ENUM('TEACHER', 'STUDENT') NOT NULL,
    avatar VARCHAR(255),
    email VARCHAR(100),
    phone VARCHAR(20),
    status TINYINT DEFAULT 1,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

#### 题目表 (question)

```sql
CREATE TABLE question (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    type ENUM('SINGLE', 'MULTIPLE', 'JUDGE', 'FILL', 'SHORT_ANSWER') NOT NULL,
    difficulty ENUM('EASY', 'MEDIUM', 'HARD') NOT NULL,
    content TEXT NOT NULL,
    options JSON,
    answer TEXT NOT NULL,
    analysis TEXT,
    score DECIMAL(5,2) DEFAULT 0,
    creator_id BIGINT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

#### 试卷表 (paper)

```sql
CREATE TABLE paper (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    title VARCHAR(200) NOT NULL,
    total_score DECIMAL(5,2) NOT NULL,
    duration INT NOT NULL COMMENT '考试时长(分钟)',
    status ENUM('DRAFT', 'PUBLISHED') DEFAULT 'DRAFT',
    creator_id BIGINT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

#### 试卷题目关联表 (paper_question)

```sql
CREATE TABLE paper_question (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    paper_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    score DECIMAL(5,2) NOT NULL,
    sort_order INT DEFAULT 0,
    FOREIGN KEY (paper_id) REFERENCES paper(id),
    FOREIGN KEY (question_id) REFERENCES question(id)
);
```

#### 课程表 (course)

```sql
CREATE TABLE course (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    teacher_id BIGINT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

#### 课程注册表 (course_enrollment)

```sql
CREATE TABLE course_enrollment (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    enrolled_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (course_id) REFERENCES course(id),
    FOREIGN KEY (student_id) REFERENCES user(id),
    UNIQUE KEY uk_course_student (course_id, student_id)
);
```

#### 考试记录表 (exam_record)

```sql
CREATE TABLE exam_record (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    paper_id BIGINT NOT NULL,
    course_id BIGINT,
    start_time DATETIME,
    submit_time DATETIME,
    score DECIMAL(5,2),
    status ENUM('NOT_STARTED', 'IN_PROGRESS', 'SUBMITTED', 'GRADED') DEFAULT 'NOT_STARTED',
    is_graded TINYINT DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (student_id) REFERENCES user(id),
    FOREIGN KEY (paper_id) REFERENCES paper(id)
);
```

#### 答题记录表 (answer_record)

```sql
CREATE TABLE answer_record (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    exam_record_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    user_answer TEXT,
    is_correct TINYINT,
    score DECIMAL(5,2),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (exam_record_id) REFERENCES exam_record(id),
    FOREIGN KEY (question_id) REFERENCES question(id)
);
```

#### 错题表 (wrong_question)

```sql
CREATE TABLE wrong_question (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    wrong_count INT DEFAULT 1,
    last_wrong_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (student_id) REFERENCES user(id),
    FOREIGN KEY (question_id) REFERENCES question(id),
    UNIQUE KEY uk_student_question (student_id, question_id)
);
```

---

## 六、功能模块设计

### 6.1 认证模块

#### 功能点
- 用户登录（教师/学生）
- 密码BCrypt加密
- JWT Token生成与验证
- 路由守卫权限控制

#### API接口

```
POST /api/auth/login          # 用户登录
POST /api/auth/logout         # 用户登出
GET  /api/auth/userInfo       # 获取当前用户信息
```

### 6.2 教师端模块

#### 6.2.1 工作概览
- 题目总数、试卷总数、学生总数统计
- 题型分布图表（ECharts饼图）
- 难度分布图表（ECharts柱状图）
- 考试趋势图表（ECharts折线图）

#### 6.2.2 题库管理
- 题目列表（分页、筛选：题型/难度）
- 新增题目
- 编辑题目
- 删除题目
- 支持题型：单选、多选、判断、填空、简答

#### 6.2.3 试卷管理
- 试卷列表（分页、筛选：状态）
- 新增试卷
- 编辑试卷
- 发布/草稿状态切换

#### 6.2.4 手动组卷
- 从题库选择题目
- 设置每题分值
- 自动计算总分
- 题目排序

#### 6.2.5 随机组卷
- 按题型配置数量
- 按难度配置比例
- 系统自动抽题
- 自动计算总分

#### 6.2.6 课程管理
- 课程列表（分页）
- 新增/编辑课程
- 课程学生管理（穿梭框）

#### 6.2.7 成绩管理
- 考试记录列表
- 成绩详情查看
- 成绩筛选（姓名/试卷/时间）
- 成绩导出

#### 6.2.8 PDF报告
- 单个学生成绩报告
- 包含：考试信息、得分、答题详情
- 后端iText生成
- 前端jsPDF导出

### 6.3 学生端模块

#### 6.3.1 学习概览
- 已完成考试数、平均分、错题数量
- 可参加考试列表
- 快捷入口

#### 6.3.2 我的课程
- 已加入课程列表
- 课程详情、教师信息
- 考试入口

#### 6.3.3 在线答题
- 倒计时功能
- 答题卡展示
- 上一题/下一题导航
- 自动保存（可选）
- 交卷确认
- 超时自动提交

#### 6.3.4 我的成绩
- 成绩列表
- 平均分、及格率、最高分统计
- 成绩详情查看
- PDF报告导出

#### 6.3.5 学习分析
- 成绩趋势图表（ECharts折线图）
- 考试对比分析

#### 6.3.6 错题本
- 错题列表（去重、累加错误次数）
- 错题详情
- 重新练习入口

#### 6.3.7 AI学习助手
- 对话界面
- 复习计划建议
- 考前冲刺建议
- 错题方向提问
- DeepSeek API集成

---

## 七、关键接口设计

### 7.1 认证接口

```java
// 登录请求
POST /api/auth/login
Request: {
    "username": "string",
    "password": "string"
}
Response: {
    "code": 200,
    "data": {
        "token": "string",
        "user": {
            "id": 1,
            "username": "string",
            "role": "TEACHER",
            "realName": "string"
        }
    }
}
```

### 7.2 题库接口

```java
// 获取题目列表
GET /api/questions?page=1&size=10&type=SINGLE&difficulty=EASY
Response: {
    "code": 200,
    "data": {
        "records": [...],
        "total": 100,
        "pages": 10
    }
}

// 创建题目
POST /api/questions
Request: {
    "type": "SINGLE",
    "difficulty": "MEDIUM",
    "content": "题目内容",
    "options": ["A.选项1", "B.选项2", "C.选项3", "D.选项4"],
    "answer": "A",
    "analysis": "解析",
    "score": 5.0
}
```

### 7.3 试卷接口

```java
// 创建试卷
POST /api/papers
Request: {
    "title": "期中考试",
    "totalScore": 100,
    "duration": 120,
    "questionIds": [1, 2, 3],
    "scores": [10, 10, 20]
}

// 随机组卷
POST /api/papers/random
Request: {
    "title": "随机测试",
    "duration": 60,
    "rules": [
        {"type": "SINGLE", "count": 10, "score": 2},
        {"type": "MULTIPLE", "count": 5, "score": 4},
        {"type": "JUDGE", "count": 5, "score": 2}
    ]
}
```

### 7.4 考试接口

```java
// 开始考试
POST /api/exams/start
Request: {
    "paperId": 1,
    "courseId": 1
}
Response: {
    "code": 200,
    "data": {
        "examRecordId": 1,
        "paper": {...},
        "startTime": "2024-01-01T10:00:00",
        "duration": 120
    }
}

// 保存答案
POST /api/exams/{examRecordId}/answers
Request: {
    "answers": [
        {"questionId": 1, "answer": "A"},
        {"questionId": 2, "answer": "AC"},
        {"questionId": 3, "answer": "正确"}
    ]
}

// 交卷
POST /api/exams/{examRecordId}/submit
```

### 7.5 成绩接口

```java
// 获取成绩列表
GET /api/scores?page=1&size=10
Response: {
    "code": 200,
    "data": {
        "records": [
            {
                "id": 1,
                "paperTitle": "期中考试",
                "score": 85,
                "totalScore": 100,
                "scoreRate": 0.85,
                "submitTime": "2024-01-01T12:00:00",
                "status": "GRADED"
            }
        ],
        "total": 10,
        "pages": 1
    }
}

// 获取成绩详情
GET /api/scores/{examRecordId}
Response: {
    "code": 200,
    "data": {
        "examRecord": {...},
        "paper": {...},
        "answerRecords": [
            {
                "questionId": 1,
                "content": "题目内容",
                "type": "SINGLE",
                "userAnswer": "A",
                "correctAnswer": "A",
                "isCorrect": true,
                "score": 10
            }
        ]
    }
}
```

### 7.6 AI助手接口

```java
// AI对话
POST /api/ai/chat
Request: {
    "message": "请帮我制定复习计划",
    "context": {
        "wrongQuestions": [...],
        "recentScores": [...]
    }
}
Response: {
    "code": 200,
    "data": {
        "reply": "根据您的学习情况，建议..."
    }
}
```

---

## 八、开发任务清单（按优先级）

### 阶段一：基础架构搭建（第1周）

| 任务 | 优先级 | 预估工时 |
|------|--------|----------|
| 后端Spring Boot项目初始化 | P0 | 4h |
| 前端Vue项目初始化 | P0 | 4h |
| 数据库表结构创建 | P0 | 4h |
| 统一响应封装（Result） | P0 | 2h |
| 全局异常处理 | P0 | 2h |
| 跨域配置 | P0 | 1h |
| MyBatis-Plus配置 | P0 | 2h |
| Knife4j API文档配置 | P0 | 2h |
| 前端Axios封装与拦截器 | P0 | 4h |
| 前端路由配置与守卫 | P0 | 4h |
| 前端布局组件（教师/学生） | P0 | 6h |
| 前端全局样式与CSS变量 | P0 | 4h |

### 阶段二：认证模块（第2周）

| 任务 | 优先级 | 预估工时 |
|------|--------|----------|
| 用户表实体类与Mapper | P0 | 2h |
| 登录接口（教师/学生） | P0 | 4h |
| BCrypt密码加密 | P0 | 2h |
| JWT Token生成与验证 | P0 | 6h |
| 登录页面前端 | P0 | 6h |
| 路由守卫实现 | P0 | 4h |

### 阶段三：教师端核心模块（第3-5周）

| 任务 | 优先级 | 预估工时 |
|------|--------|----------|
| 题目实体类与Mapper | P0 | 2h |
| 题库管理CRUD接口 | P0 | 8h |
| 题库管理前端页面 | P0 | 8h |
| 试卷实体类与Mapper | P0 | 2h |
| 试卷管理CRUD接口 | P0 | 6h |
| 试卷管理前端页面 | P0 | 8h |
| 手动组卷接口 | P0 | 6h |
| 手动组卷前端页面 | P0 | 8h |
| 随机组卷接口 | P0 | 6h |
| 随机组卷前端页面 | P0 | 6h |
| 课程管理接口 | P0 | 4h |
| 课程管理前端页面 | P0 | 6h |
| 课程学生管理（穿梭框） | P0 | 6h |
| 教师工作概览接口 | P1 | 4h |
| 教师工作概览页面（ECharts） | P1 | 6h |

### 阶段四：学生端核心模块（第6-8周）

| 任务 | 优先级 | 预估工时 |
|------|--------|----------|
| 考试记录实体类与Mapper | P0 | 2h |
| 答题记录实体类与Mapper | P0 | 2h |
| 开始考试接口 | P0 | 4h |
| 保存答题接口 | P0 | 4h |
| 交卷接口 | P0 | 6h |
| 自动批改接口（客观题） | P0 | 6h |
| 在线答题前端页面 | P0 | 12h |
| 倒计时功能 | P0 | 4h |
| 答题卡组件 | P0 | 6h |
| 我的课程接口 | P0 | 4h |
| 我的课程前端页面 | P0 | 6h |
| 我的成绩接口 | P0 | 4h |
| 我的成绩前端页面 | P0 | 6h |
| 学生学习概览接口 | P1 | 4h |
| 学生学习概览页面 | P1 | 6h |

### 阶段五：高级功能模块（第9-11周）

| 任务 | 优先级 | 预估工时 |
|------|--------|----------|
| 错题记录接口 | P1 | 4h |
| 错题本前端页面 | P1 | 6h |
| 成绩统计接口（题型/难度分布） | P1 | 6h |
| 学习分析图表（ECharts） | P1 | 6h |
| 成绩详情弹窗 | P1 | 4h |
| PDF报告生成（iText后端） | P2 | 8h |
| PDF导出（jsPDF前端） | P2 | 6h |
| AI助手接口封装 | P2 | 6h |
| DeepSeek API集成 | P2 | 8h |
| AI助手前端页面 | P2 | 8h |

### 阶段六：优化与部署（第12周）

| 任务 | 优先级 | 预估工时 |
|------|--------|----------|
| 性能优化（SQL优化、缓存） | P2 | 8h |
| 代码重构与规范 | P2 | 6h |
| 单元测试编写 | P2 | 8h |
| Docker配置 | P2 | 4h |
| Nginx配置 | P2 | 2h |
| 项目部署测试 | P2 | 4h |

---

## 九、时间规划

### 9.1 里程碑节点

| 里程碑 | 时间 | 交付物 |
|--------|------|--------|
| M1: 基础架构完成 | 第1周末 | 项目骨架、数据库、公共模块 |
| M2: 认证模块完成 | 第2周末 | 登录功能、权限控制 |
| M3: 教师端核心完成 | 第5周末 | 题库、试卷、课程管理 |
| M4: 学生端核心完成 | 第8周末 | 答题、成绩、批改功能 |
| M5: 高级功能完成 | 第11周末 | AI助手、PDF、统计分析 |
| M6: 项目上线 | 第12周末 | 部署文档、上线运行 |

### 9.2 总体工时估算

| 模块 | 工时 |
|------|------|
| 基础架构 | 39h |
| 认证模块 | 24h |
| 教师端模块 | 92h |
| 学生端模块 | 74h |
| 高级功能模块 | 62h |
| 优化与部署 | 32h |
| **总计** | **323h** |

按每天6小时有效开发时间，约需**54个工作日**（约11周）。

---

## 十、开发规范

### 10.1 后端规范

- 分层架构：Controller → Service → Mapper
- 统一响应格式：`Result<T>`
- 统一异常处理：`@RestControllerAdvice`
- 接口文档：Knife4j自动生成
- 命名规范：驼峰命名，表名下划线

### 10.2 前端规范

- 组件化开发：单文件组件
- API集中管理：`api/`目录
- 路由懒加载
- Pinia状态管理
- CSS预处理器：SCSS
- 样式规范：遵循UI设计规范

### 10.3 Git规范

- 分支策略：main / develop / feature/*
- 提交信息：feat/fix/docs/refactor
- 代码审查：PR合并前Review

---

## 十一、风险与应对

| 风险 | 影响 | 应对措施 |
|------|------|----------|
| 开发周期长 | 高 | 严格按优先级迭代，MVP先行 |
| 技术栈复杂 | 中 | 充分学习，参考官方文档 |
| AI接口不稳定 | 中 | 预留降级方案，本地Mock |
| 前后端联调 | 中 | 接口先行，联调专用环境 |

---

## 十二、扩展方向

1. **JWT + Redis**：完善Token刷新与黑名单机制
2. **WebSocket**：考试倒计时实时同步、自动保存
3. **文件上传**：题目图片、课件附件
4. **消息通知**：考试发布通知、成绩发布通知
5. **数据导出**：Excel成绩导出
6. **防作弊**：切屏检测、人脸识别
7. **小程序端**：移动端答题

---

## 附录：数据库ER图

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│    user     │     │  question   │     │    paper    │
├─────────────┤     ├─────────────┤     ├─────────────┤
│ id (PK)     │     │ id (PK)     │     │ id (PK)     │
│ username    │     │ type        │     │ title       │
│ password    │     │ difficulty  │     │ total_score │
│ real_name   │     │ content     │     │ duration    │
│ role        │     │ options     │     │ status      │
│ avatar      │     │ answer      │     │ creator_id  │
│ email       │     │ analysis    │     │ created_at  │
│ phone       │     │ score       │     │ updated_at  │
│ status      │     │ creator_id  │     └──────┬──────┘
│ created_at  │     │ created_at  │            │
│ updated_at  │     │ updated_at  │            │
└──────┬──────┘     └──────┬──────┘            │
       │                   │                   │
       │    ┌──────────────┴───────────────┐   │
       │    │       paper_question          │   │
       │    ├───────────────────────────────┤   │
       │    │ id (PK)                       │   │
       │    │ paper_id (FK)                 │   │
       │    │ question_id (FK)              │   │
       │    │ score                         │   │
       │    │ sort_order                    │   │
       │    └───────────────────────────────┘   │
       │                                        │
       │    ┌──────────────┐     ┌─────────────┴──────┐
       │    │   course     │     │   exam_record      │
       │    ├──────────────┤     ├────────────────────┤
       │    │ id (PK)      │     │ id (PK)            │
       │    │ name         │     │ student_id (FK)    │
       │    │ description  │     │ paper_id (FK)      │
       │    │ teacher_id   │     │ course_id (FK)     │
       │    │ created_at   │     │ start_time         │
       │    │ updated_at   │     │ submit_time        │
       │    └──────┬───────┘     │ score              │
       │           │             │ status             │
       │           │             │ is_graded          │
       │           │             │ created_at         │
       │           │             └─────────┬──────────┘
       │           │                       │
       │    ┌──────┴───────────┐    ┌──────┴──────────┐
       │    │ course_enrollment │    │ answer_record   │
       │    ├──────────────────┤    ├─────────────────┤
       │    │ id (PK)          │    │ id (PK)         │
       │    │ course_id (FK)   │    │ exam_record_id  │
       │    │ student_id (FK)  │    │ question_id(FK) │
       │    │ enrolled_at      │    │ user_answer     │
       │    └──────────────────┘    │ is_correct      │
       │                            │ score           │
       │                            │ created_at      │
       │                            └────────┬────────┘
       │                                     │
       │    ┌────────────────┐               │
       └────│ wrong_question │               │
            ├────────────────┤               │
            │ id (PK)        │               │
            │ student_id(FK) │               │
            │ question_id(FK)│               │
            │ wrong_count    │               │
            │ last_wrong_time│               │
            │ created_at     │               │
            └────────────────┘               │
                                             │
            ┌────────────────────────────────┘
            │
            └──→ 引用 question 表
```

---

**文档版本**：v1.0  
**创建日期**：2026-06-03  
**最后更新**：2026-06-03
