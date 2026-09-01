-- ============================================================
-- P3-3 建设项目 数据权限列（dept_id / user_id）
-- 与 p3_01 同理：为 citms_construction_project 增加两列供 DataScopeAspect 过滤，
-- 并回填既有 20 行种子数据（dept_id 取上报人部门，user_id=reporter_id）。
-- 幂等：已存在的列跳过。
-- ============================================================

SET @db = 'ry';
SET @tbl = 'citms_construction_project';

-- 增加 dept_id
SET @sql = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=@db AND TABLE_NAME=@tbl AND COLUMN_NAME='dept_id') = 0,
    'ALTER TABLE citms_construction_project ADD COLUMN dept_id BIGINT DEFAULT NULL COMMENT ''上报人部门ID(数据权限:部门/部门及下级过滤用)'' AFTER reporter_id',
    'SELECT 1'
  )
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 增加 user_id
SET @sql = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=@db AND TABLE_NAME=@tbl AND COLUMN_NAME='user_id') = 0,
    'ALTER TABLE citms_construction_project ADD COLUMN user_id BIGINT DEFAULT NULL COMMENT ''上报人用户ID(数据权限:仅本人过滤用,与reporter_id语义一致)'' AFTER dept_id',
    'SELECT 1'
  )
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 回填（仅补 NULL）
UPDATE citms_construction_project i
SET i.dept_id = (SELECT u.dept_id FROM sys_user u WHERE u.user_id = i.reporter_id),
    i.user_id = i.reporter_id
WHERE i.dept_id IS NULL OR i.user_id IS NULL;

-- 校验
SELECT
  (SELECT COUNT(*) FROM citms_construction_project WHERE is_deleted=0)                            AS total_rows,
  (SELECT COUNT(*) FROM citms_construction_project WHERE is_deleted=0 AND dept_id IS NOT NULL)  AS with_dept,
  (SELECT COUNT(*) FROM citms_construction_project WHERE is_deleted=0 AND user_id IS NOT NULL)  AS with_user;
