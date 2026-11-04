-- ============================================================================
-- scripts/cleanup_probe_data.sql
--
-- R2 验收修复 · 批次 3 · P3-3（3-I）—— 验收探针残留数据清理
--
-- 【用途】
--   每次验收 / 探针走查之后执行，清掉探针脚本写入的「验收探针」数据，
--   避免污染演示数据、影响统计口径与截图证据。
--
-- 【来源】
--   R2 报告附录 C「实测残留数据清理（复核后执行）」：
--     docs/acceptance_v1/R2_一期需求验收报告.md:241-248
--   探针脚本：docs/acceptance_v1/probe_acceptance.py / probe_acceptance2.py /
--             probe_acceptance3.py（写入 projectName / plotName / enterpriseName）
--
-- 【执行方式】
--   docker exec -i citms-mysql mysql --default-character-set=utf8mb4 \
--       -uroot -ppassword ry < scripts/cleanup_probe_data.sql
--
-- 【安全约定】
--   ① 幂等：可重复执行；无命中行时不产生任何删除。
--   ② 删除前必须先跑「步骤 0」核对命中行数（脚本已内置 SELECT）。
--   ③ 删除顺序：**先子表后主表**（审核明细 → 审核记录 → 附件 → 回收站 → 主表）。
--   ④ 只按「验收探针」前缀精确匹配主表行；子表按 (business_type, business_id)
--      **成对匹配** —— 绝不能只按 business_id 匹配：不同业务线的 id 会撞号
--      （实测 id=32 同时存在 LAND 探针行与 CONSTRUCTION/TAX 的合法回收站行）。
--   ⑤ 不触碰 sys_user 等若依原生表，不跑 p1_01 / p5_02。
--
-- 【影响面】仅影响被「验收探针」标记的数据行，不影响任何业务数据。
-- ============================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 步骤 0：删除前核对命中行数（R4 §六 红线：DELETE 前先 SELECT 核对命中行数）
-- ---------------------------------------------------------------------------
SELECT '0-1 citms_investment_project' AS step, id, project_name AS target_name, is_deleted
  FROM citms_investment_project WHERE project_name LIKE '验收探针%'
UNION ALL
SELECT '0-2 citms_land_transfer', id, plot_name, is_deleted
  FROM citms_land_transfer WHERE plot_name LIKE '验收探针%'
UNION ALL
SELECT '0-3 citms_tax_data', id, enterprise_name, is_deleted
  FROM citms_tax_data WHERE enterprise_name LIKE '验收探针%'
UNION ALL
SELECT '0-4 citms_construction_project', id, project_name, is_deleted
  FROM citms_construction_project WHERE project_name LIKE '验收探针%'
UNION ALL
SELECT '0-5 citms_enterprise', id, enterprise_name, is_deleted
  FROM citms_enterprise WHERE enterprise_name LIKE '验收探针%'
UNION ALL
SELECT '0-6 citms_notice', id, title, is_deleted
  FROM citms_notice WHERE title LIKE '验收探针%'
UNION ALL
SELECT '0-7 citms_message', id, title, 0
  FROM citms_message WHERE title LIKE '验收探针%' OR content LIKE '%验收探针%';

-- ---------------------------------------------------------------------------
-- 步骤 1：先清子表
-- ---------------------------------------------------------------------------

-- 1.1 审核变更明细（挂在 citms_audit_record.audit_id 之下）
DELETE d
  FROM citms_audit_change_detail d
  JOIN citms_audit_record a ON a.audit_id = d.audit_id
  LEFT JOIN citms_investment_project p ON a.business_type = 'INVESTMENT' AND a.business_id = p.id
  LEFT JOIN citms_land_transfer       l ON a.business_type = 'LAND'        AND a.business_id = l.id
  LEFT JOIN citms_tax_data            t ON a.business_type = 'TAX'         AND a.business_id = t.id
 WHERE (p.id IS NOT NULL AND p.project_name    LIKE '验收探针%')
    OR (l.id IS NOT NULL AND l.plot_name       LIKE '验收探针%')
    OR (t.id IS NOT NULL AND t.enterprise_name LIKE '验收探针%');

-- 1.2 审核记录（按 business_type + business_id 成对匹配探针主表行）
DELETE a
  FROM citms_audit_record a
  LEFT JOIN citms_investment_project p ON a.business_type = 'INVESTMENT' AND a.business_id = p.id
  LEFT JOIN citms_land_transfer       l ON a.business_type = 'LAND'        AND a.business_id = l.id
  LEFT JOIN citms_tax_data            t ON a.business_type = 'TAX'         AND a.business_id = t.id
 WHERE (p.id IS NOT NULL AND p.project_name    LIKE '验收探针%')
    OR (l.id IS NOT NULL AND l.plot_name       LIKE '验收探针%')
    OR (t.id IS NOT NULL AND t.enterprise_name LIKE '验收探针%');

-- 1.3 附件（business_type + business_id 成对匹配；另按文件名标记兜底）
DELETE att
  FROM citms_attachment att
  LEFT JOIN citms_investment_project p ON att.business_type = 'INVESTMENT' AND att.business_id = p.id
  LEFT JOIN citms_land_transfer       l ON att.business_type = 'LAND'        AND att.business_id = l.id
  LEFT JOIN citms_tax_data            t ON att.business_type = 'TAX'         AND att.business_id = t.id
 WHERE (p.id IS NOT NULL AND p.project_name    LIKE '验收探针%')
    OR (l.id IS NOT NULL AND l.plot_name       LIKE '验收探针%')
    OR (t.id IS NOT NULL AND t.enterprise_name LIKE '验收探针%')
    OR att.file_name LIKE '验收探针%';

-- 1.4 回收站快照（business_type + business_id 成对匹配；另按快照内容兜底）
DELETE rb
  FROM citms_recycle_bin rb
  LEFT JOIN citms_investment_project p ON rb.business_type = 'INVESTMENT' AND rb.business_id = p.id
  LEFT JOIN citms_land_transfer       l ON rb.business_type = 'LAND'        AND rb.business_id = l.id
  LEFT JOIN citms_tax_data            t ON rb.business_type = 'TAX'         AND rb.business_id = t.id
 WHERE (p.id IS NOT NULL AND p.project_name    LIKE '验收探针%')
    OR (l.id IS NOT NULL AND l.plot_name       LIKE '验收探针%')
    OR (t.id IS NOT NULL AND t.enterprise_name LIKE '验收探针%')
    OR rb.original_data LIKE '%验收探针%';

-- ---------------------------------------------------------------------------
-- 步骤 2：清主表（探针写入的业务行）
-- ---------------------------------------------------------------------------
DELETE FROM citms_investment_project  WHERE project_name    LIKE '验收探针%';
DELETE FROM citms_land_transfer       WHERE plot_name       LIKE '验收探针%';
DELETE FROM citms_tax_data            WHERE enterprise_name LIKE '验收探针%';
DELETE FROM citms_construction_project WHERE project_name    LIKE '验收探针%';
DELETE FROM citms_enterprise          WHERE enterprise_name LIKE '验收探针%';
DELETE FROM citms_notice              WHERE title            LIKE '验收探针%';
DELETE FROM citms_message             WHERE title            LIKE '验收探针%'
                                      OR content          LIKE '%验收探针%';

-- ---------------------------------------------------------------------------
-- 步骤 3：复查（残留计数应全为 0；>0 说明有漏网的匹配式，需补脚本）
-- ---------------------------------------------------------------------------
SELECT '3-1 invest' AS check_item, COUNT(*) AS residue FROM citms_investment_project  WHERE project_name    LIKE '验收探针%'
UNION ALL SELECT '3-2 land',    COUNT(*) FROM citms_land_transfer       WHERE plot_name       LIKE '验收探针%'
UNION ALL SELECT '3-3 tax',     COUNT(*) FROM citms_tax_data            WHERE enterprise_name LIKE '验收探针%'
UNION ALL SELECT '3-4 construct', COUNT(*) FROM citms_construction_project WHERE project_name LIKE '验收探针%'
UNION ALL SELECT '3-5 enterprise', COUNT(*) FROM citms_enterprise       WHERE enterprise_name LIKE '验收探针%'
UNION ALL SELECT '3-6 notice',  COUNT(*) FROM citms_notice              WHERE title            LIKE '验收探针%'
UNION ALL SELECT '3-7 message', COUNT(*) FROM citms_message             WHERE title LIKE '验收探针%' OR content LIKE '%验收探针%'
UNION ALL SELECT '3-8 attachment', COUNT(*) FROM citms_attachment       WHERE file_name        LIKE '验收探针%';
