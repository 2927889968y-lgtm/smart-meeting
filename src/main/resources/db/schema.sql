-- 智能会议系统数据库结构 (MySQL 8.0)
CREATE DATABASE IF NOT EXISTS smart_meeting DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE smart_meeting;

CREATE TABLE IF NOT EXISTS member (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(50)  NOT NULL COMMENT '会员名称',
    password     VARCHAR(64)  NOT NULL COMMENT '登录密码(SHA-256)',
    phone        VARCHAR(20)  NOT NULL COMMENT '联系方式',
    user_type    VARCHAR(20)  NOT NULL COMMENT '用户类型：个人用户/企业用户',
    member_start DATETIME     NOT NULL COMMENT '会员开始时间',
    member_end   DATETIME     NOT NULL COMMENT '会员结束时间',
    create_time  DATETIME     NOT NULL COMMENT '创建时间',
    UNIQUE KEY uk_member_name (name),
    UNIQUE KEY uk_member_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会议注册会员表';

CREATE TABLE IF NOT EXISTS meeting (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    title        VARCHAR(100) NOT NULL COMMENT '会议主题',
    host_id      INT          NOT NULL COMMENT '主持人ID',
    host_name    VARCHAR(50)  NOT NULL COMMENT '主持人名称',
    start_time   DATETIME     NOT NULL COMMENT '开始时间',
    end_time     DATETIME     NULL COMMENT '结束时间',
    status       VARCHAR(20)  NOT NULL COMMENT '状态：进行中/已结束',
    video_path   VARCHAR(500) NULL COMMENT '会议视频文件',
    screen_path  VARCHAR(500) NULL COMMENT '屏幕共享录制文件',
    audio_path   VARCHAR(500) NULL COMMENT '提取出的音频文件',
    duration_sec INT          NOT NULL DEFAULT 0 COMMENT '会议时长(秒)',
    KEY idx_meeting_host (host_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会议记录表';

CREATE TABLE IF NOT EXISTS minutes (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    meeting_id  INT          NOT NULL COMMENT '关联会议ID',
    title       VARCHAR(150) NOT NULL COMMENT '纪要标题',
    content     TEXT         NOT NULL COMMENT '纪要文本',
    create_time DATETIME     NOT NULL COMMENT '生成时间',
    KEY idx_minutes_meeting (meeting_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会议纪要表';

CREATE TABLE IF NOT EXISTS recharge_order (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    member_id  INT           NOT NULL COMMENT '会员ID',
    plan_code  VARCHAR(20)   NOT NULL COMMENT '套餐编码',
    plan_name  VARCHAR(30)   NOT NULL COMMENT '套餐名称',
    days       INT           NOT NULL COMMENT '会员天数',
    amount     DECIMAL(10,2) NOT NULL COMMENT '支付金额',
    pay_method VARCHAR(20)   NOT NULL COMMENT '支付方式',
    pay_time   DATETIME      NOT NULL COMMENT '支付时间',
    status     VARCHAR(20)   NOT NULL COMMENT '订单状态',
    KEY idx_order_member (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员充值订单表';