-- =====================================================================
-- R2 批次 2-B【P1-8】：收回普通查看员（citms_viewer）的越权授权
--
-- 背景：R2 验收 P1-8 + R3 复核 D-3 —— 普通查看员被授予了 PRD 4.2 明确为「-」的
--   权限位，且**前后端双重超授**（前端 accounts.js 硬编码表 + 后端 sys_role_menu）。
--   PRD 4.2「角色权限矩阵」对普通查看员的规定：
--     数据统计        → 「-」（无权限）
--     审核管理        → 「-」（无权限）
--     数据中心-查看列表 → 「指定范围」（保留）
--     系统首页/通知公告-查看/信息上报-列表 → ✓（保留）
--
-- 本脚本收回 viewer（role_key='citms_viewer'）的 4 个越权菜单：
--     2011 审核管理     → citms:audit:list
--     2018 招商项目分析 → citms:stat:invest
--     2019 建设项目分析 → citms:stat:construct
--     2020 土地出让分析 → citms:stat:land
--
-- ⚠️ 只动 citms_viewer 一个角色：
--     PRD 4.2 中「数据分析师」（citms_analyst）与「领导决策层」（citms_leader）
--     的数据统计列均为 ✓，**不得误删**。
--
--   前端侧同步（config/accounts.js 的 viewer 权限块删 3 个 citms:stat:*）
--   —— 两套授权必须一次性收敛，否则改完一边另一边仍放行。
--
--   幂等：DELETE 天然幂等，可重复执行。
--   注意：逻辑删除的业务数据不受影响 —— 本脚本只删「角色-菜单授权」关系行。
--
-- 执行库：ry  MySQL 5.7 @127.0.0.1:3307（容器 citms-mysql）
-- 执行：docker exec -i citms-mysql mysql -uroot -ppassword -D ry < sql/r4_02_viewer_perm_revoke.sql
-- 回滚：见文件末尾（重新授权这 4 条）
-- =====================================================================

USE ry;

-- ---------------------------------------------------------------------
-- 1) 收回 viewer 的 4 个越权授权
-- ---------------------------------------------------------------------
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
WHERE r.role_key = 'citms_viewer'
  AND rm.menu_id IN (2011, 2018, 2019, 2020);

-- ---------------------------------------------------------------------
-- 2) Defensive：确保 analyst / leader 的统计权未被误删（若缺失则补回）
--    PRD 4.2：数据分析师 ✓、领导决策层 ✓ —— 数据统计列均为有权限。
--    用 INSERT IGNORE 语义（ON DUPLICATE KEY UPDATE）保证幂等。
-- ---------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN (SELECT 2018 AS menu_id UNION ALL SELECT 2019 UNION ALL SELECT 2020) m
WHERE r.role_key IN ('citms_analyst', 'citms_leader')
ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);

-- =====================================================================
-- 校验（可选）：
-- SELECT r.role_key, m.menu_id, m.menu_name, m.perms
-- FROM sys_role_menu rm
-- JOIN sys_role r ON r.role_id = rm.role_id
-- JOIN sys_menu m ON m.menu_id = rm.menu_id
-- WHERE m.menu_id IN (2011, 2018, 2019, 2020)
-- ORDER BY r.role_key, m.menu_id;
--
-- 回滚（把 4 条重新授给 viewer）：
-- INSERT INTO sys_role_menu (role_id, menu_id)
-- SELECT r.role_id, m.menu_id
-- FROM sys_role r
-- CROSS JOIN (SELECT 2011 AS menu_id UNION ALL SELECT 2018 UNION ALL SELECT 2019 UNION ALL SELECT 2020) m
-- WHERE r.role_key = 'citms_viewer'
-- ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);
-- =====================================================================
