-- P5 T1: 补齐招商实体字段（PRD 第 1 组缺口）
-- 新增 contact_person（项目负责人）/ contact_phone（项目负责人联系方式）
-- 幂等：先检查列是否存在再 ALTER

USE ry;

-- 幂等添加 contact_person
SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS 
    WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_investment_project' AND COLUMN_NAME = 'contact_person');
SET @sql = IF(@col_exists = 0, 
    'ALTER TABLE citms_investment_project ADD COLUMN contact_person VARCHAR(100) DEFAULT NULL COMMENT ''项目负责人'' AFTER finance_phone',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 幂等添加 contact_phone
SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS 
    WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_investment_project' AND COLUMN_NAME = 'contact_phone');
SET @sql = IF(@col_exists = 0, 
    'ALTER TABLE citms_investment_project ADD COLUMN contact_phone VARCHAR(50) DEFAULT NULL COMMENT ''项目负责人联系方式'' AFTER contact_person',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 验证
SELECT COLUMN_NAME, COLUMN_TYPE, COLUMN_COMMENT 
FROM information_schema.COLUMNS 
WHERE TABLE_SCHEMA = 'ry' AND TABLE_NAME = 'citms_investment_project' 
AND COLUMN_NAME IN ('contact_person', 'contact_phone');
