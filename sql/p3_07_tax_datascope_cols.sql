-- ============================================================
-- P3-7 税务数据模块 数据权限列补充 + 历史数据回填
-- 说明：
--   为 citms_tax_data 增加 dept_id / user_id 两列，供 @DataScope 做数据权限过滤。
--   现有 29 行演示数据回填：user_id = reporter_id，dept_id = 上报人所属部门。
--   注意：业务唯一约束为 (tax_id_number, tax_period, tax_type) 三元组（uk_tax_triple，D-05），
--        本脚本只补数据权限列，不动三元组约束。
-- 幂等：先判断列是否存在，避免重复执行报错。
-- ============================================================

-- 1) 增加数据权限列（幂等）
SET @db = DATABASE();
SET @has_dept = (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'citms_tax_data' AND COLUMN_NAME = 'dept_id');
SET @has_user = (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'citms_tax_data' AND COLUMN_NAME = 'user_id');

SET @sql = IF(@has_dept = 0,
  'ALTER TABLE citms_tax_data ADD COLUMN dept_id BIGINT DEFAULT NULL COMMENT ''数据权限:上报人部门ID'' AFTER update_time',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(@has_user = 0,
  'ALTER TABLE citms_tax_data ADD COLUMN user_id BIGINT DEFAULT NULL COMMENT ''数据权限:上报人用户ID（与 reporter_id 取值一致）'' AFTER dept_id',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) 回填历史数据：user_id=reporter_id，dept_id=上报人部门
UPDATE citms_tax_data t
JOIN sys_user su ON su.user_id = t.reporter_id
SET t.user_id = t.reporter_id,
    t.dept_id = su.dept_id
WHERE t.dept_id IS NULL OR t.user_id IS NULL;

-- 核验
SELECT
  (SELECT COUNT(*) FROM citms_tax_data WHERE is_deleted = 0)                    AS total_rows,
  (SELECT COUNT(*) FROM citms_tax_data WHERE is_deleted = 0 AND dept_id IS NOT NULL) AS rows_with_dept,
  (SELECT COUNT(*) FROM citms_tax_data WHERE is_deleted = 0 AND user_id IS NOT NULL) AS rows_with_user;
