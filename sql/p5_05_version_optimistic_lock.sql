-- =====================================================================
-- P5-修复 ②: version 乐观锁铺齐其余 4 个业务表
-- 目标库：ry（MySQL 5.7 @ 3307）
-- 背景：
--   P5 修复第 3 批已在 citms_investment_project 落地 version 乐观锁
--   （resultMap + selectVo + update 的 version = version + 1 与
--    WHERE version = #{version}，Service 层 rows == 0 抛异常）。
--   本脚本把同一机制铺齐其余 4 个业务表，消除并发写丢失更新风险。
-- 涉及表：
--   citms_construction_project（建设）
--   citms_land_transfer       （土地出让）
--   citms_tax_data            （税务）
--   citms_notice              （通知公告）
-- 列定义与 citms_investment_project.version 完全一致：
--   int(11) NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'
-- 幂等：逐表用 information_schema 判断后再 ALTER，可重复执行。
-- =====================================================================

USE ry;

-- ---------- citms_construction_project ----------
SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_construction_project' AND COLUMN_NAME='version');
SET @s = IF(@c = 0,
    'ALTER TABLE citms_construction_project ADD COLUMN version INT NOT NULL DEFAULT 0 COMMENT ''乐观锁版本号''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------- citms_land_transfer ----------
SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_land_transfer' AND COLUMN_NAME='version');
SET @s = IF(@c = 0,
    'ALTER TABLE citms_land_transfer ADD COLUMN version INT NOT NULL DEFAULT 0 COMMENT ''乐观锁版本号''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------- citms_tax_data ----------
SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_tax_data' AND COLUMN_NAME='version');
SET @s = IF(@c = 0,
    'ALTER TABLE citms_tax_data ADD COLUMN version INT NOT NULL DEFAULT 0 COMMENT ''乐观锁版本号''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------- citms_notice ----------
SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA='ry' AND TABLE_NAME='citms_notice' AND COLUMN_NAME='version');
SET @s = IF(@c = 0,
    'ALTER TABLE citms_notice ADD COLUMN version INT NOT NULL DEFAULT 0 COMMENT ''乐观锁版本号''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------- 校验（可选）：应返回 5 行 ----------
-- SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
--   FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA='ry' AND COLUMN_NAME='version'
--    AND TABLE_NAME IN ('citms_investment_project','citms_construction_project',
--                       'citms_land_transfer','citms_tax_data','citms_notice');
