-- =====================================================================
-- P3-01 招商引资项目表：补数据权限关联列
-- 目标库：ry（MySQL 5.7.31 @ 3307）
-- 背景：
--   数据权限切面 DataScopeAspect 对 scope=5(仅本人) 拼 `i.user_id = ?`，
--   对 scope=3(本部门)/4(本部门及下级) 拼 `i.dept_id IN (...)`。
--   原表无 dept_id / user_id 列，无法承接数据权限过滤，故补两列：
--     dept_id —— 上报人所属部门（用于部门/部门及下级数据权限）
--     user_id —— 上报人用户ID（用于仅本人数据权限；与 reporter_id 语义一致，专供切面使用）
-- 可重复执行：先判断列是否存在，存在则跳过。
-- =====================================================================

USE ry;

-- 1) 加列（IF NOT EXISTS 由存储过程模拟，避免 1060 报错）
SET @exist_dept = (SELECT COUNT(*) FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_investment_project' AND COLUMN_NAME='dept_id');
SET @exist_user = (SELECT COUNT(*) FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_investment_project' AND COLUMN_NAME='user_id');

SET @sql = IF(@exist_dept = 0,
  'ALTER TABLE citms_investment_project ADD COLUMN dept_id BIGINT DEFAULT NULL COMMENT ''上报人部门ID(数据权限用)''',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(@exist_user = 0,
  'ALTER TABLE citms_investment_project ADD COLUMN user_id BIGINT DEFAULT NULL COMMENT ''上报人用户ID(数据权限用)''',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) 回填现有数据：dept_id 取上报人所属部门，user_id = 上报人ID
UPDATE citms_investment_project i
SET i.dept_id = (SELECT u.dept_id FROM sys_user u WHERE u.user_id = i.reporter_id),
    i.user_id = i.reporter_id
WHERE i.dept_id IS NULL OR i.user_id IS NULL;

-- 3) 校验
SELECT COUNT(*) AS total,
       SUM(CASE WHEN dept_id IS NOT NULL THEN 1 ELSE 0 END) AS with_dept,
       SUM(CASE WHEN user_id IS NOT NULL THEN 1 ELSE 0 END) AS with_user
FROM citms_investment_project;
