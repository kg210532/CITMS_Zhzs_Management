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
