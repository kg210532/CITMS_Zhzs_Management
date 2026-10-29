-- =====================================================================
-- CITMS P11-2：性能索引（对应评审 P1-3 / P3-11）
--
-- 背景：4 张业务表与 citms_audit_record 的 dept_id / user_id / create_time 全无索引，
--   而 @DataScope 生成的过滤条件正是 `dept_id IN (...) OR user_id = ?`；
--   首页待办计数与统计趋势因此退化为全表扫。注意：既有 idx_*_dept 索引实际建在
--   input_unit 列上（名不符实），本脚本不删它，只补真正需要的列。
--
-- 幂等：MySQL 5.7 没有 CREATE INDEX IF NOT EXISTS，故用 information_schema 判断后
--   动态 PREPARE/EXECUTE；可重复执行（第二次起走「skip」分支）。
--   注意 4 条硬要求：① TABLE_SCHEMA=DATABASE() 不写死库名；② 跳过分支给 SELECT '...'；
--   ③ 必须 DEALLOCATE PREPARE；④ 不用 DELIMITER/存储过程（保证 mysql < / JDBC 都能跑）。
--
-- 执行库：ry  MySQL 5.7 @127.0.0.1:3307（容器 citms-mysql）
-- 执行：docker exec -i citms-mysql mysql -uroot -ppassword -D ry < sql/p11_02_perf_index.sql
-- 回滚：见文件末尾逐条 DROP INDEX（本脚本不 DROP 任何既有索引）
-- =====================================================================

-- [01] idx_p11_inv_ds(dept_id, user_id) —— 数据权限追加的 dept_id IN(...) OR user_id=?
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_investment_project` ADD INDEX `idx_p11_inv_ds` (`dept_id`,`user_id`)',
            'SELECT ''idx_p11_inv_ds exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_investment_project'
    AND INDEX_NAME = 'idx_p11_inv_ds'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [02] idx_p11_inv_todo(is_deleted, audit_status, user_id) —— 首页待办 draft/rejected 计数
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_investment_project` ADD INDEX `idx_p11_inv_todo` (`is_deleted`,`audit_status`,`user_id`)',
            'SELECT ''idx_p11_inv_todo exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_investment_project'
    AND INDEX_NAME = 'idx_p11_inv_todo'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [03] idx_p11_inv_sign(sign_time) —— 统计趋势（YEAR(sign_time) 改写为半开区间后可用）
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_investment_project` ADD INDEX `idx_p11_inv_sign` (`sign_time`)',
            'SELECT ''idx_p11_inv_sign exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_investment_project'
    AND INDEX_NAME = 'idx_p11_inv_sign'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [04] idx_p11_inv_report(report_time) —— 上报时间范围筛选
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_investment_project` ADD INDEX `idx_p11_inv_report` (`report_time`)',
            'SELECT ''idx_p11_inv_report exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_investment_project'
    AND INDEX_NAME = 'idx_p11_inv_report'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [05] idx_p11_con_ds(dept_id, user_id) —— 数据权限
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_construction_project` ADD INDEX `idx_p11_con_ds` (`dept_id`,`user_id`)',
            'SELECT ''idx_p11_con_ds exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_construction_project'
    AND INDEX_NAME = 'idx_p11_con_ds'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [06] idx_p11_con_todo(is_deleted, audit_status, user_id) —— 首页待办计数
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_construction_project` ADD INDEX `idx_p11_con_todo` (`is_deleted`,`audit_status`,`user_id`)',
            'SELECT ''idx_p11_con_todo exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_construction_project'
    AND INDEX_NAME = 'idx_p11_con_todo'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [07] idx_p11_con_report(report_time) —— 统计趋势（半开区间）
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_construction_project` ADD INDEX `idx_p11_con_report` (`report_time`)',
            'SELECT ''idx_p11_con_report exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_construction_project'
    AND INDEX_NAME = 'idx_p11_con_report'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [08] idx_p11_land_ds(dept_id, user_id) —— 数据权限
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_land_transfer` ADD INDEX `idx_p11_land_ds` (`dept_id`,`user_id`)',
            'SELECT ''idx_p11_land_ds exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_land_transfer'
    AND INDEX_NAME = 'idx_p11_land_ds'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [09] idx_p11_land_todo(is_deleted, audit_status, user_id) —— 首页待办计数
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_land_transfer` ADD INDEX `idx_p11_land_todo` (`is_deleted`,`audit_status`,`user_id`)',
            'SELECT ''idx_p11_land_todo exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_land_transfer'
    AND INDEX_NAME = 'idx_p11_land_todo'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [10] idx_p11_land_report(report_time) —— 统计趋势（半开区间）
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_land_transfer` ADD INDEX `idx_p11_land_report` (`report_time`)',
            'SELECT ''idx_p11_land_report exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_land_transfer'
    AND INDEX_NAME = 'idx_p11_land_report'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [11] idx_p11_tax_ds(dept_id, user_id) —— 数据权限
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_tax_data` ADD INDEX `idx_p11_tax_ds` (`dept_id`,`user_id`)',
            'SELECT ''idx_p11_tax_ds exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_tax_data'
    AND INDEX_NAME = 'idx_p11_tax_ds'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [12] idx_p11_tax_todo(is_deleted, audit_status, user_id) —— 首页待办计数
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_tax_data` ADD INDEX `idx_p11_tax_todo` (`is_deleted`,`audit_status`,`user_id`)',
            'SELECT ''idx_p11_tax_todo exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_tax_data'
    AND INDEX_NAME = 'idx_p11_tax_todo'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [13] idx_p11_tax_report(report_time) —— 统计趋势（半开区间）
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_tax_data` ADD INDEX `idx_p11_tax_report` (`report_time`)',
            'SELECT ''idx_p11_tax_report exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_tax_data'
    AND INDEX_NAME = 'idx_p11_tax_report'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [14] idx_p11_audit_ds(dept_id, user_id) —— 审核列表数据权限
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_audit_record` ADD INDEX `idx_p11_audit_ds` (`dept_id`,`user_id`)',
            'SELECT ''idx_p11_audit_ds exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_audit_record'
    AND INDEX_NAME = 'idx_p11_audit_ds'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [15] idx_p11_audit_pending(is_deleted, status, apply_time) —— 待办 PENDING 计数 + 待办日历按 apply_time 分组
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_audit_record` ADD INDEX `idx_p11_audit_pending` (`is_deleted`,`status`,`apply_time`)',
            'SELECT ''idx_p11_audit_pending exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_audit_record'
    AND INDEX_NAME = 'idx_p11_audit_pending'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [16] idx_p11_notice_ds(dept_id, user_id) —— 公告数据权限
SET @sql = (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE `citms_notice` ADD INDEX `idx_p11_notice_ds` (`dept_id`,`user_id`)',
            'SELECT ''idx_p11_notice_ds exists, skip'' ')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'citms_notice'
    AND INDEX_NAME = 'idx_p11_notice_ds'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 校验：列出本次涉及表的全部索引（人工核对） ----------
SELECT TABLE_NAME, INDEX_NAME, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS cols
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('citms_investment_project', 'citms_construction_project',
                     'citms_land_transfer', 'citms_tax_data', 'citms_audit_record', 'citms_notice')
GROUP BY TABLE_NAME, INDEX_NAME
ORDER BY TABLE_NAME, INDEX_NAME;

-- ---------- 回滚（按需逐条执行，不要整段跑） ----------
-- ALTER TABLE `citms_investment_project` DROP INDEX `idx_p11_inv_ds`;
-- ALTER TABLE `citms_investment_project` DROP INDEX `idx_p11_inv_todo`;
-- ALTER TABLE `citms_investment_project` DROP INDEX `idx_p11_inv_sign`;
-- ALTER TABLE `citms_investment_project` DROP INDEX `idx_p11_inv_report`;
-- ALTER TABLE `citms_construction_project` DROP INDEX `idx_p11_con_ds`;
-- ALTER TABLE `citms_construction_project` DROP INDEX `idx_p11_con_todo`;
-- ALTER TABLE `citms_construction_project` DROP INDEX `idx_p11_con_report`;
-- ALTER TABLE `citms_land_transfer` DROP INDEX `idx_p11_land_ds`;
-- ALTER TABLE `citms_land_transfer` DROP INDEX `idx_p11_land_todo`;
-- ALTER TABLE `citms_land_transfer` DROP INDEX `idx_p11_land_report`;
-- ALTER TABLE `citms_tax_data` DROP INDEX `idx_p11_tax_ds`;
-- ALTER TABLE `citms_tax_data` DROP INDEX `idx_p11_tax_todo`;
-- ALTER TABLE `citms_tax_data` DROP INDEX `idx_p11_tax_report`;
-- ALTER TABLE `citms_audit_record` DROP INDEX `idx_p11_audit_ds`;
-- ALTER TABLE `citms_audit_record` DROP INDEX `idx_p11_audit_pending`;
-- ALTER TABLE `citms_notice` DROP INDEX `idx_p11_notice_ds`;
