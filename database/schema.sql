-- ============================================================
-- 时序搭子 数据库建表脚本
-- 依据 docs/project-spec.md 第 6 节（14 张核心表）
-- MySQL 8.0 / InnoDB / utf8mb4
-- 重复执行安全：先 DROP 再 CREATE（仅限开发环境，生产禁用 DROP）
-- ============================================================

SET NAMES utf8mb4;
USE timesbuddy;

-- 1. 用户账号
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`    VARCHAR(50)  NOT NULL COMMENT '用户名',
    `password`    VARCHAR(255) NOT NULL COMMENT '密码（BCrypt 哈希）',
    `nickname`    VARCHAR(50)  NULL COMMENT '昵称',
    `email`       VARCHAR(100) NULL COMMENT '邮箱',
    `avatar`      VARCHAR(255) NULL COMMENT '头像地址',
    `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1-正常 0-禁用',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户账号';

-- 2. 用户时间和规划偏好
DROP TABLE IF EXISTS `user_preference`;
CREATE TABLE `user_preference` (
    `id`                      BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`                 BIGINT       NOT NULL COMMENT '用户 ID',
    `daily_available_minutes` INT          NOT NULL DEFAULT 240 COMMENT '每日可用学习分钟数',
    `preferred_start_time`    TIME         NOT NULL DEFAULT '08:00:00' COMMENT '每日开始时间',
    `preferred_end_time`      TIME         NOT NULL DEFAULT '22:00:00' COMMENT '每日结束时间',
    `rest_duration`           INT          NOT NULL DEFAULT 10 COMMENT '任务间隔休息分钟数',
    `planning_style`          VARCHAR(30)  NOT NULL DEFAULT 'BALANCED' COMMENT '规划风格：BALANCED/FOCUSED/FLEXIBLE',
    `preference_json`         JSON         NULL COMMENT '扩展偏好',
    `create_time`             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户偏好';

-- 3. 任务主表
DROP TABLE IF EXISTS `task`;
CREATE TABLE `task` (
    `id`               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`          BIGINT       NOT NULL COMMENT '所属用户',
    `project_id`       BIGINT       NULL COMMENT '所属项目',
    `title`            VARCHAR(200) NOT NULL COMMENT '任务标题',
    `description`      TEXT         NULL COMMENT '任务描述',
    `task_type`        VARCHAR(30)  NOT NULL DEFAULT 'ASSIGNMENT' COMMENT '类型：ASSIGNMENT/EXAM/COMPETITION/PROJECT/PERSONAL',
    `priority`         TINYINT      NOT NULL DEFAULT 2 COMMENT '优先级：1-高 2-中 3-低',
    `status`           VARCHAR(30)  NOT NULL DEFAULT 'TODO' COMMENT '状态：TODO/IN_PROGRESS/COMPLETED/CANCELLED',
    `start_time`       DATETIME     NULL COMMENT '开始时间',
    `deadline`         DATETIME     NULL COMMENT '截止时间',
    `estimated_minutes` INT         NULL COMMENT '预计耗时（分钟）',
    `actual_minutes`   INT          NOT NULL DEFAULT 0 COMMENT '实际耗时（分钟）',
    `progress`         INT          NOT NULL DEFAULT 0 COMMENT '进度 0-100',
    `risk_score`       DECIMAL(5,2) NOT NULL DEFAULT 0 COMMENT 'DDL 风险分数 0-100',
    `source`           VARCHAR(30)  NOT NULL DEFAULT 'MANUAL' COMMENT '来源：MANUAL/AI/IMPORT',
    `is_deleted`       TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-否 1-是',
    `create_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_status` (`user_id`, `status`),
    KEY `idx_user_deadline` (`user_id`, `deadline`),
    KEY `idx_project_id` (`project_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '任务主表';

-- 4. 任务子任务
DROP TABLE IF EXISTS `task_subtask`;
CREATE TABLE `task_subtask` (
    `id`               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `task_id`          BIGINT       NOT NULL COMMENT '所属任务',
    `title`            VARCHAR(200) NOT NULL COMMENT '子任务标题',
    `description`      TEXT         NULL COMMENT '子任务描述',
    `estimated_minutes` INT         NULL COMMENT '预计耗时（分钟）',
    `deadline`         DATETIME     NULL COMMENT '截止时间',
    `sort_order`       INT          NOT NULL DEFAULT 0 COMMENT '排序序号',
    `status`           VARCHAR(30)  NOT NULL DEFAULT 'TODO' COMMENT '状态：TODO/IN_PROGRESS/COMPLETED/CANCELLED',
    `create_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_task_id` (`task_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '任务子任务';

-- 5. 日程安排
DROP TABLE IF EXISTS `schedule`;
CREATE TABLE `schedule` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`       BIGINT       NOT NULL COMMENT '所属用户',
    `task_id`       BIGINT       NULL COMMENT '关联任务',
    `title`         VARCHAR(200) NOT NULL COMMENT '日程标题',
    `start_time`    DATETIME     NOT NULL COMMENT '开始时间',
    `end_time`      DATETIME     NOT NULL COMMENT '结束时间',
    `schedule_date` DATE         NOT NULL COMMENT '日程日期（便于按日查询）',
    `status`        VARCHAR(30)  NOT NULL DEFAULT 'PLANNED' COMMENT '状态：PLANNED/DONE/MISSED/CANCELLED',
    `source`        VARCHAR(30)  NOT NULL DEFAULT 'MANUAL' COMMENT '来源：MANUAL/AI_PLAN',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_date` (`user_id`, `schedule_date`),
    KEY `idx_task_id` (`task_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '日程安排';

-- 6. 任务提醒
DROP TABLE IF EXISTS `task_reminder`;
CREATE TABLE `task_reminder` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    `task_id`     BIGINT      NOT NULL COMMENT '关联任务',
    `user_id`     BIGINT      NOT NULL COMMENT '所属用户',
    `remind_time` DATETIME    NOT NULL COMMENT '提醒时间',
    `remind_type` VARCHAR(30) NOT NULL DEFAULT 'IN_APP' COMMENT '类型：IN_APP/EMAIL',
    `status`      TINYINT     NOT NULL DEFAULT 0 COMMENT '状态：0-待发送 1-已发送',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_task_id` (`task_id`),
    KEY `idx_user_remind` (`user_id`, `remind_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '任务提醒';

-- 7. Agent 会话
DROP TABLE IF EXISTS `agent_session`;
CREATE TABLE `agent_session` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`      BIGINT       NOT NULL COMMENT '所属用户',
    `session_type` VARCHAR(30)  NOT NULL DEFAULT 'PLANNING' COMMENT '类型：PLANNING/REPLAN/DAILY_ADVICE',
    `title`        VARCHAR(200) NULL COMMENT '会话标题',
    `status`       VARCHAR(30)  NOT NULL DEFAULT 'RUNNING' COMMENT '状态：RUNNING/FINISHED/FAILED',
    `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `finish_time`  DATETIME     NULL COMMENT '结束时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Agent 会话';

-- 8. Agent 角色消息
DROP TABLE IF EXISTS `agent_message`;
CREATE TABLE `agent_message` (
    `id`           BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `session_id`   BIGINT   NOT NULL COMMENT '所属会话',
    `agent_role`   VARCHAR(50) NOT NULL COMMENT '角色：ORCHESTRATOR/DEADLINE/STUDY/TIME/DECISION/USER/SYSTEM',
    `message_type` VARCHAR(30) NOT NULL DEFAULT 'TEXT' COMMENT '类型：TEXT/TOOL_CALL/TOOL_RESULT/ERROR',
    `content`      LONGTEXT NULL COMMENT '消息文本内容',
    `input_json`   JSON     NULL COMMENT '工具调用入参',
    `output_json`  JSON     NULL COMMENT '工具调用出参/结构化输出',
    `create_time`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_session_id` (`session_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Agent 角色消息';

-- 9. AI 规划结果
DROP TABLE IF EXISTS `agent_plan`;
CREATE TABLE `agent_plan` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`      BIGINT       NOT NULL COMMENT '所属用户',
    `session_id`   BIGINT       NOT NULL COMMENT '所属会话',
    `plan_title`   VARCHAR(200) NOT NULL COMMENT '方案标题',
    `plan_content` JSON         NOT NULL COMMENT '结构化方案内容',
    `evaluation`   TEXT         NULL COMMENT '方案优缺点评估',
    `status`       VARCHAR(30)  NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/CONFIRMED/REJECTED/APPLIED/FAILED',
    `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `confirm_time` DATETIME     NULL COMMENT '确认时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_session_id` (`session_id`),
    KEY `idx_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'AI 规划结果';

-- 10. 知识文件
DROP TABLE IF EXISTS `knowledge_file`;
CREATE TABLE `knowledge_file` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`      BIGINT       NOT NULL COMMENT '所属用户',
    `file_name`    VARCHAR(255) NOT NULL COMMENT '原始文件名',
    `storage_name` VARCHAR(255) NOT NULL COMMENT '随机存储名（防路径穿越）',
    `file_path`    VARCHAR(500) NOT NULL COMMENT '存储路径',
    `file_type`    VARCHAR(30)  NOT NULL COMMENT '类型：PDF/DOCX/PPTX',
    `file_size`    BIGINT       NOT NULL COMMENT '文件大小（字节）',
    `parse_status` VARCHAR(30)  NOT NULL DEFAULT 'PENDING' COMMENT '解析状态：PENDING/PARSING/SUCCESS/FAILED',
    `summary`      TEXT         NULL COMMENT 'AI 摘要',
    `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '知识文件';

-- 11. 文档文本片段
DROP TABLE IF EXISTS `knowledge_chunk`;
CREATE TABLE `knowledge_chunk` (
    `id`          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `file_id`     BIGINT   NOT NULL COMMENT '所属文件',
    `chunk_index` INT      NOT NULL COMMENT '片段序号',
    `content`     TEXT     NOT NULL COMMENT '片段文本',
    `vector_id`   VARCHAR(100) NULL COMMENT '向量库 ID（可选扩展）',
    `page_number` INT      NULL COMMENT '来源页码',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_file_id` (`file_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '文档文本片段';

-- 12. 个人目标
DROP TABLE IF EXISTS `goal`;
CREATE TABLE `goal` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT       NOT NULL COMMENT '所属用户',
    `title`       VARCHAR(200) NOT NULL COMMENT '目标标题',
    `description` TEXT         NULL COMMENT '目标描述',
    `goal_type`   VARCHAR(30)  NOT NULL DEFAULT 'PERSONAL' COMMENT '类型：EXAM/CODING/FITNESS/PERSONAL 等',
    `start_date`  DATE         NULL COMMENT '开始日期',
    `target_date` DATE         NULL COMMENT '目标日期',
    `progress`    INT          NOT NULL DEFAULT 0 COMMENT '进度 0-100',
    `status`      VARCHAR(30)  NOT NULL DEFAULT 'IN_PROGRESS' COMMENT '状态：IN_PROGRESS/COMPLETED/PAUSED/CANCELLED',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '个人目标';

-- 13. 个人项目
DROP TABLE IF EXISTS `project`;
CREATE TABLE `project` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT       NOT NULL COMMENT '所属用户',
    `goal_id`     BIGINT       NULL COMMENT '关联目标',
    `name`        VARCHAR(200) NOT NULL COMMENT '项目名称',
    `description` TEXT         NULL COMMENT '项目描述',
    `start_date`  DATE         NULL COMMENT '开始日期',
    `end_date`    DATE         NULL COMMENT '结束日期',
    `status`      VARCHAR(30)  NOT NULL DEFAULT 'IN_PROGRESS' COMMENT '状态：IN_PROGRESS/COMPLETED/PAUSED/CANCELLED',
    `progress`    INT          NOT NULL DEFAULT 0 COMMENT '进度 0-100',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_goal_id` (`goal_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '个人项目';

-- 14. 成长记录
DROP TABLE IF EXISTS `growth_record`;
CREATE TABLE `growth_record` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT       NOT NULL COMMENT '所属用户',
    `record_type` VARCHAR(30)  NOT NULL COMMENT '类型：TASK_DONE/NO_DELAY/GOAL_DONE/POINT',
    `related_id`  BIGINT       NULL COMMENT '关联业务 ID',
    `points`      INT          NOT NULL DEFAULT 0 COMMENT '积分变动',
    `description` VARCHAR(500) NULL COMMENT '描述',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_type_time` (`user_id`, `record_type`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '成长记录';
