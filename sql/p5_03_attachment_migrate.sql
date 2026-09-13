-- =====================================================================
-- P5 T2: 附件表结构迁移（旧表加列，方案 A）
-- 目标库：ry（MySQL 5.7 @ 3307）
-- 说明：
--   1. 现网 citms_attachment 为 P1 旧结构（有 attachment_id/file_type/uploader_id，
--      无 upload_by/dept_id/user_id）
--   2. p5_02 用 CREATE TABLE IF NOT EXISTS → 表已存在则静默跳过，不改造结构
--   3. 本脚本用幂等 ALTER 补 3 列（upload_by / dept_id / user_id），
--      保留旧列（attachment_id / file_type / uploader_id）兼容存量数据
--   4. 回填 upload_by = uploader_id（uploader_id 存的是用户名）
-- =====================================================================

USE ry;

-- 幂等添加 upload_by
SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_attachment' AND COLUMN_NAME = 'upload_by');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE citms_attachment ADD COLUMN upload_by VARCHAR(64) DEFAULT NULL COMMENT ''上传人'' AFTER file_size',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 幂等添加 dept_id
SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_attachment' AND COLUMN_NAME = 'dept_id');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE citms_attachment ADD COLUMN dept_id BIGINT DEFAULT NULL COMMENT ''上传人部门ID(数据权限)'' AFTER upload_time',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 幂等添加 user_id
SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_attachment' AND COLUMN_NAME = 'user_id');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE citms_attachment ADD COLUMN user_id BIGINT DEFAULT NULL COMMENT ''上传人用户ID(数据权限)'' AFTER dept_id',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 幂等添加索引（仅当列已存在且索引不存在时）
SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_attachment' AND INDEX_NAME = 'idx_att_dept');
SET @sql = IF(@idx_exists = 0,
    'ALTER TABLE citms_attachment ADD KEY idx_att_dept (dept_id)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_attachment' AND INDEX_NAME = 'idx_att_user');
SET @sql = IF(@idx_exists = 0,
    'ALTER TABLE citms_attachment ADD KEY idx_att_user (user_id)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 回填 upload_by = uploader_id（uploader_id 存的是用户名，upload_by 也是用户名）
UPDATE citms_attachment
SET upload_by = uploader_id
WHERE upload_by IS NULL AND uploader_id IS NOT NULL;

-- 验证
SELECT COLUMN_NAME, COLUMN_TYPE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_attachment'
ORDER BY ORDINAL_POSITION;
