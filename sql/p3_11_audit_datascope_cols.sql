-- ============================================================
-- P3-11 审核记录 数据权限列（dept_id / user_id）+ 变更明细列（change_detail）
-- 说明（幂等）：
--   线上 citms_audit_record 在 P1 阶段已先行获得 dept_id / user_id / change_detail 三列，
--   但 citms_audit_record 的 dept_id/user_id 仍可能因历史数据未回填。
--   本脚本：列不存在才 ALTER（information_schema 守卫），随后按 applicant_id 回填部门。
--   对应 p1_01_schema.sql 的 CREATE TABLE 也已补充这三列，保证全新重建一致。
-- ============================================================

-- 1) dept_id（申请人部门，数据权限过滤用）
SET @has_dept = (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_audit_record' AND COLUMN_NAME='dept_id');
SET @sql1 = IF(@has_dept=0,
  "ALTER TABLE citms_audit_record ADD COLUMN dept_id BIGINT DEFAULT NULL COMMENT '数据权限:申请人部门ID' AFTER applicant_id",
  "SELECT 1");
PREPARE s1 FROM @sql1; EXECUTE s1; DEALLOCATE PREPARE s1;

-- 2) user_id（申请人用户，数据权限过滤用）
SET @has_user = (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_audit_record' AND COLUMN_NAME='user_id');
SET @sql2 = IF(@has_user=0,
  "ALTER TABLE citms_audit_record ADD COLUMN user_id BIGINT DEFAULT NULL COMMENT '数据权限:申请人用户ID' AFTER dept_id",
  "SELECT 1");
PREPARE s2 FROM @sql2; EXECUTE s2; DEALLOCATE PREPARE s2;

-- 3) change_detail（ADD/UPDATE 申请说明）
SET @has_cd = (SELECT COUNT(*) FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_audit_record' AND COLUMN_NAME='change_detail');
SET @sql3 = IF(@has_cd=0,
  "ALTER TABLE citms_audit_record ADD COLUMN change_detail VARCHAR(1000) DEFAULT '' COMMENT '变更明细(ADD/UPDATE 申请说明)' AFTER apply_reason",
  "SELECT 1");
PREPARE s3 FROM @sql3; EXECUTE s3; DEALLOCATE PREPARE s3;

-- 4) 回填：按 applicant_id 关联申请人所在部门（幂等）
UPDATE citms_audit_record a
JOIN sys_user u ON a.applicant_id = u.user_id
SET a.dept_id = u.dept_id,
    a.user_id = a.applicant_id
WHERE a.is_deleted = 0
  AND a.dept_id IS NULL;

-- 5) 校验：不应再有 dept_id 为空的未删除记录
-- SELECT COUNT(*) FROM citms_audit_record WHERE is_deleted=0 AND dept_id IS NULL;
