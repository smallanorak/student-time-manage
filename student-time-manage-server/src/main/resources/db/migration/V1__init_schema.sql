-- 初始建表：学生时间管理。utf8mb4，通用字段 id/created_at/updated_at/is_deleted。
-- 业务隔离边界为 family_id；除 user / user_identity / user_credential 外，业务表均含 family_id。

CREATE TABLE `user` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT,
    `nickname`   VARCHAR(100) NULL,
    `avatar_url` VARCHAR(255) NULL,
    `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted` TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户主表';

CREATE TABLE `user_identity` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`       BIGINT       NOT NULL,
    `identity_type` VARCHAR(20) NOT NULL,
    `identifier`    VARCHAR(64) NOT NULL,
    `created_at`    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_type_identifier` (`identity_type`, `identifier`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '第三方身份绑定（账号跨端归并）';

CREATE TABLE `family` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT,
    `name`       VARCHAR(100) NULL,
    `owner_id`   BIGINT       NOT NULL,
    `status`     TINYINT      NOT NULL DEFAULT 0 COMMENT '0-正常，1-已解散',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted` TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_owner_id` (`owner_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '家庭表';

CREATE TABLE `family_member` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT,
    `family_id`  BIGINT       NOT NULL,
    `user_id`    BIGINT       NOT NULL,
    `role`       TINYINT      NOT NULL COMMENT '0-主家长，1-共管家长，2-孩子',
    `alias`      VARCHAR(100) NULL,
    `status`     TINYINT      NOT NULL DEFAULT 0 COMMENT '0-待确认，1-正常，2-已移除',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted` TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_family_user` (`family_id`, `user_id`),
    KEY `idx_student` (`family_id`, `role`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '家庭成员表';

CREATE TABLE `task_template` (
    `id`                BIGINT       NOT NULL AUTO_INCREMENT,
    `family_id`         BIGINT       NOT NULL,
    `student_id`        BIGINT       NOT NULL,
    `creator_id`        BIGINT       NOT NULL,
    `name`              VARCHAR(100) NOT NULL,
    `task_desc`         VARCHAR(255) NULL,
    `cycle_type`        TINYINT      NOT NULL COMMENT '0-单次，1-每周指定天数，2-固定日期',
    `cycle_value`       VARCHAR(100) NULL,
    `start_time`        TIME         NOT NULL,
    `end_time`          TIME         NOT NULL,
    `points_rule`      TINYINT      NOT NULL COMMENT '0-按时全额，1-超时打折，2-超时不计',
    `points_value`      INT          NOT NULL,
    `overtime_points`   INT          NULL,
    `reminder_interval` TINYINT      NULL DEFAULT 5,
    `status`            TINYINT      NOT NULL DEFAULT 0 COMMENT '0-启用，1-停用',
    `created_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted`       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_family_student` (`family_id`, `student_id`),
    KEY `idx_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '任务模板表';

CREATE TABLE `task_instance` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT,
    `family_id`     BIGINT       NOT NULL,
    `template_id`   BIGINT       NOT NULL,
    `student_id`    BIGINT       NOT NULL,
    `task_name`     VARCHAR(100) NOT NULL,
    `task_desc`     VARCHAR(255) NULL,
    `task_date`     DATE         NOT NULL,
    `start_at`      DATETIME     NOT NULL,
    `end_at`        DATETIME     NOT NULL,
    `status`        TINYINT      NOT NULL COMMENT '0-待开始，1-待审核，2-已完成，3-已驳回，4-未完成，5-请假，6-跳过，7-已取消',
    `points_rule`   TINYINT      NOT NULL,
    `points_value`  INT          NOT NULL,
    `overtime_points` INT        NULL,
    `check_in_time` DATETIME    NULL,
    `attachments`   VARCHAR(500) NULL,
    `reviewer_id`   BIGINT       NULL,
    `review_time`   DATETIME     NULL,
    `review_note`   VARCHAR(255) NULL,
    `is_overtime`  TINYINT      NOT NULL DEFAULT 0,
    `actual_points` INT          NOT NULL DEFAULT 0,
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted`    TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tpl_student_date` (`template_id`, `student_id`, `task_date`),
    KEY `idx_family_student_date` (`family_id`, `student_id`, `task_date`),
    KEY `idx_status` (`status`),
    KEY `idx_end_at` (`end_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '任务实例表';

CREATE TABLE `reminder_record` (
    `id`               BIGINT       NOT NULL AUTO_INCREMENT,
    `family_id`       BIGINT       NOT NULL,
    `task_instance_id` BIGINT       NOT NULL,
    `student_id`      BIGINT       NOT NULL,
    `plan_time`       DATETIME     NOT NULL,
    `channel`         VARCHAR(20)  NULL,
    `send_status`     TINYINT      NOT NULL DEFAULT 0 COMMENT '0-待发送，1-已发送，2-失败，3-已终止',
    `send_count`      INT          NOT NULL DEFAULT 0,
    `sent_at`         DATETIME     NULL,
    `created_at`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `is_deleted`      TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_plan_status` (`plan_time`, `send_status`),
    KEY `idx_instance_id` (`task_instance_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '提醒记录表';

CREATE TABLE `points_account` (
    `id`           BIGINT   NOT NULL AUTO_INCREMENT,
    `family_id`   BIGINT   NOT NULL,
    `student_id`  BIGINT   NOT NULL,
    `cached_total` INT     NOT NULL DEFAULT 0,
    `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted`  TINYINT  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_family_student` (`family_id`, `student_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '积分账户表（余额以流水为准）';

CREATE TABLE `points_detail` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT,
    `family_id`    BIGINT       NOT NULL,
    `student_id`   BIGINT       NOT NULL,
    `change_type`  TINYINT      NOT NULL COMMENT '0-任务完成，1-超时完成，2-目标奖励，3-商品兑换，4-家长调整',
    `change_points` INT         NOT NULL,
    `after_points` INT          NOT NULL,
    `ref_type`    VARCHAR(20)  NULL,
    `ref_id`      BIGINT       NULL,
    `remark`      VARCHAR(255) NULL,
    `operator_id` BIGINT       NULL,
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_family_student_time` (`family_id`, `student_id`, `created_at`),
    KEY `idx_ref` (`ref_type`, `ref_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '积分流水表（不可变）';

CREATE TABLE `reward_goal` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT,
    `family_id`     BIGINT       NOT NULL,
    `student_id`    BIGINT       NOT NULL,
    `creator_id`    BIGINT       NOT NULL,
    `goal_name`     VARCHAR(100) NOT NULL,
    `goal_type`     TINYINT      NOT NULL COMMENT '0-连续打卡天数，1-完成率，2-无超时次数',
    `target_value`  INT          NOT NULL,
    `window_type`   TINYINT      NULL COMMENT '0-滚动，1-自然周，2-自定义区间',
    `reward_type`   TINYINT      NOT NULL COMMENT '0-积分，1-商品',
    `reward_points` INT          NULL,
    `reward_goods_id` BIGINT    NULL,
    `status`        TINYINT      NOT NULL DEFAULT 0 COMMENT '0-未达成，1-已达成待兑现，2-已兑现，3-已取消',
    `achieve_time`  DATETIME     NULL,
    `fulfill_time`  DATETIME     NULL,
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted`   TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_family_student` (`family_id`, `student_id`),
    KEY `idx_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '奖励目标表';

CREATE TABLE `reward_goods` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT,
    `family_id`    BIGINT       NOT NULL,
    `name`         VARCHAR(100) NOT NULL,
    `goods_desc`   VARCHAR(255) NULL,
    `icon_url`     VARCHAR(255) NULL,
    `cost_points`  INT          NOT NULL,
    `stock_type`   TINYINT      NOT NULL COMMENT '0-不限量，1-限量',
    `stock_total`  INT          NULL,
    `stock_remaining` INT       NULL,
    `status`       TINYINT      NOT NULL DEFAULT 0 COMMENT '0-上架，1-下架',
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted`   TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_family_status` (`family_id`, `status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '奖励商品表';

CREATE TABLE `exchange_record` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT,
    `family_id`    BIGINT       NOT NULL,
    `student_id`   BIGINT       NOT NULL,
    `goods_id`     BIGINT       NOT NULL,
    `cost_points`  INT          NOT NULL,
    `status`       TINYINT      NOT NULL DEFAULT 0 COMMENT '0-待发放，1-已发放，2-已取消',
    `deliver_note` VARCHAR(255) NULL,
    `deliver_time` DATETIME     NULL,
    `operator_id`  BIGINT       NULL,
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_family_student` (`family_id`, `student_id`),
    KEY `idx_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '兑换记录表';

CREATE TABLE `audit_log` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT,
    `family_id`  BIGINT       NOT NULL,
    `operator_id` BIGINT       NULL,
    `action`      VARCHAR(50)  NOT NULL,
    `target_type` VARCHAR(20)  NULL,
    `target_id`   BIGINT       NULL,
    `detail`      VARCHAR(500) NULL,
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_family_time` (`family_id`, `created_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '操作审计表';

CREATE TABLE `user_credential` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`       BIGINT       NOT NULL,
    `identity_type` VARCHAR(20) NOT NULL,
    `phone`         VARCHAR(20)  NULL,
    `password_hash` VARCHAR(255) NULL,
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_type` (`user_id`, `identity_type`),
    UNIQUE KEY `uk_phone` (`phone`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '登录凭证表（仅 Android 手机号密码）';
