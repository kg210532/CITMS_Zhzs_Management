-- =====================================================================
-- P6-1: D-19 建设项目新增 industry_type / progress_percent 两列
-- 目标库：ry（MySQL 5.7 @ 3307）
-- 背景：
--   技术方案 §3.4 D-19 / §4.3.2：建设项目新增
--     industry_type     varchar(32)   行业类型（有父项可从招商带入，无父手工填）
--     progress_percent  decimal(5,2)  进度百分比（招商无对应字段，手工填）
--   实体 / Mapper XML 已同步补字段（resultMap / selectVo / insert / update）。
-- 涉及表：citms_construction_project
-- 幂等：用 information_schema.columns 判断列存在再 ALTER（MySQL 5.7 不支持
--       ADD COLUMN IF NOT EXISTS），可重复执行。
-- 红线：不跑 p1_01（含 18 个 DROP TABLE）；仅 ALTER 存量表。
-- =====================================================================

USE ry;

-- ---------- industry_type ----------
SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_construction_project' AND COLUMN_NAME='industry_type');
SET @s = IF(@c = 0,
    'ALTER TABLE citms_construction_project ADD COLUMN industry_type VARCHAR(32) DEFAULT NULL COMMENT ''行业类型(D-19)''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------- progress_percent ----------
SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_construction_project' AND COLUMN_NAME='progress_percent');
SET @s = IF(@c = 0,
    'ALTER TABLE citms_construction_project ADD COLUMN progress_percent DECIMAL(5,2) DEFAULT NULL COMMENT ''进度百分比(D-19)''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------- 校验（可选）：应返回 2 行 ----------
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, COLUMN_COMMENT
--   FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_construction_project'
--    AND COLUMN_NAME IN ('industry_type','progress_percent');
