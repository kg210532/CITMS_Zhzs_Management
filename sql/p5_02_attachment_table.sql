-- =====================================================================
-- ⚠️ 已废弃（DEPRECATED）· 请勿执行 ⚠️
-- =====================================================================
-- 本脚本为 P5 T2 阶段（2026-09-10）的附件表建表草案，**已被取代，禁止执行**。
--
-- 【为什么废弃】
--   它定义了 citms_attachment 的**另一套结构**，与权威定义冲突：
--     · 缺少 attachment_id / file_type / uploader_id 三个 NOT NULL 列
--     · 索引命名与权威定义不一致（idx_att_* vs idx_attach_*）
--   若在 p1_01 之前（或跳过 p1_01）执行，会建出**结构错误的表**，
--   导致应用 INSERT 报 `Unknown column 'attachment_id'`。
--
-- 【权威定义（唯二来源）】
--   1. sql/p1_01_schema.sql:252-274      — 建表（含三 NOT NULL 列 + uk_attach_id）
--   2. sql/p5_03_attachment_migrate.sql  — 补 upload_by / dept_id / user_id + 索引
--   正确执行顺序：先 p1_01，后 p5_03。**本脚本（p5_02）跳过**。
--
-- 【现状核实（2026-09-13 实测线上库 ry）】
--   · 列 19 个，含 attachment_id / file_type / uploader_id（均 NOT NULL）✓
--   · 索引 uk_attach_id / idx_attach_business / idx_attach_uploader /
--     idx_attach_deleted / idx_att_dept / idx_att_user
--   · 本脚本声明的 idx_att_business、idx_att_deleted 在库中**不存在**
--     → 证明本脚本从未被执行过（CREATE TABLE IF NOT EXISTS 被静默跳过）
--
-- 【为何保留而不删除】
--   仅作历史留存，便于回溯 P5 T2 阶段的原始设计意图。**新环境部署请忽略本文件。**
-- =====================================================================
--
-- 以下为原始脚本内容（历史留存，请勿执行）
-- =====================================================================
-- P5 T2: 附件关联表（PRD 第 10 组）
-- 目标库：ry（MySQL 5.7 @ 3307）
-- 说明：
--   1. 复用 RuoYi /common/upload 做文件落盘，本表仅存关联元数据
--   2. business_type + business_id 关联到任意业务模块（招商/建设/土地/税务）
--   3. 含 6 个公共审计字段 + 数据权限列（dept_id / user_id，归属=上传人）
--   4. 幂等：CREATE TABLE IF NOT EXISTS
-- =====================================================================

USE ry;

CREATE TABLE IF NOT EXISTS citms_attachment (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  business_type   VARCHAR(32)  NOT NULL COMMENT '业务类型(字典:citms_business_type)',
  business_id     BIGINT       NOT NULL COMMENT '业务数据内部ID',
  file_name       VARCHAR(255) NOT NULL COMMENT '原始文件名',
  file_path       VARCHAR(500) NOT NULL COMMENT '文件存储路径(相对, /profile/...)',
  file_size       BIGINT       DEFAULT 0 COMMENT '文件大小(字节)',
  upload_by       VARCHAR(64)  DEFAULT '' COMMENT '上传人',
  upload_time     DATETIME     DEFAULT NULL COMMENT '上传时间',
  dept_id         BIGINT       DEFAULT NULL COMMENT '上传人部门ID(数据权限:部门/部门及下级过滤用)',
  user_id         BIGINT       DEFAULT NULL COMMENT '上传人用户ID(数据权限:仅本人过滤用)',
  is_deleted      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否1是',
  create_by       VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time     DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by       VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time     DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_att_business (business_type, business_id),
  KEY idx_att_dept (dept_id),
  KEY idx_att_user (user_id),
  KEY idx_att_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='业务附件关联表';

-- 验证
SELECT TABLE_NAME, TABLE_COMMENT
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_attachment';
