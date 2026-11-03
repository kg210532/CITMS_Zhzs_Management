-- =====================================================================
-- R2 批次 2-A【P1-7】：删除操作独立权限位（citms:{module}:delete）
--
-- 背景：R2 验收 P1-7 —— 4 个业务模块的「删除」端点与「新增」共用同一权限位
--   （citms:{module}:report），即「能上报就能删」；前端删除按钮也无权限判断。
--   依据「把关结论 D-04：删除按钮按 OP_DELETE 权限隐藏（仅管理员）」
--   （docs/综合治税系统_需求把关结论_V1.2.md:33）+ PRD 4.2 角色权限矩阵。
--
-- 本脚本做三件事：
--   ① 新增 4 个「删除」按钮菜单（menu_type='F'）：
--        2109 招商项目删除  → citms:invest:delete   （父 2003 招商引资项目）
--        2110 建设项目删除  → citms:construct:delete（父 2004 建设项目）
--        2111 土地出让删除  → citms:land:delete     （父 2005 土地出让）
--        2112 税务数据删除  → citms:tax:delete      （父 2006 税务数据）
--      父菜单与已有的「操作」按钮（2101~2104，perms=*:report）保持一致，
--      使 delete 与 report 挂在同一功能页下，符合 RuoYi 按钮权限的常规结构。
--   ② 角色授权：仅 citms_admin（系统管理员，role_key='citms_admin'）授予这 4 位。
--      —— D-04「仅管理员」；上报员（citms_reporter）按 PRD 4.2 只有「信息上报」权，
--         删除属管理员专属操作，故不给。
--         内置 admin（若依超管）：Shiro 直接放行，无需 sys_role_menu。
--   ③ Defensive cleanup：确保其它 citms 角色不持有这 4 个删除位。
--
--   幂等：ON DUPLICATE KEY UPDATE + DELETE 兜底，可重复执行。
--   注意：RuoYi 4.8.3 的 sys_menu 用 url/target（无 path/component/status 列），
--         visible='0' 表示显示、menu_type='F' 表示按钮（不进导航树）。
--
-- 执行库：ry  MySQL 5.7 @127.0.0.1:3307（容器 citms-mysql）
-- 执行：docker exec -i citms-mysql mysql -uroot -ppassword -D ry < sql/r4_01_delete_permissions.sql
-- 回滚：见文件末尾
-- =====================================================================

USE ry;

-- ---------------------------------------------------------------------
-- 1) 新增 4 个「删除」按钮菜单（menu_type='F'）
-- ---------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2109, '招商项目删除', 2003, 2, '#', '_self', 'F', '0', '1', 'citms:invest:delete', '', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  order_num = VALUES(order_num),
  menu_type = VALUES(menu_type),
  perms = VALUES(perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2110, '建设项目删除', 2004, 2, '#', '_self', 'F', '0', '1', 'citms:construct:delete', '', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  order_num = VALUES(order_num),
  menu_type = VALUES(menu_type),
  perms = VALUES(perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2111, '土地出让删除', 2005, 2, '#', '_self', 'F', '0', '1', 'citms:land:delete', '', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  order_num = VALUES(order_num),
  menu_type = VALUES(menu_type),
  perms = VALUES(perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2112, '税务数据删除', 2006, 2, '#', '_self', 'F', '0', '1', 'citms:tax:delete', '', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  order_num = VALUES(order_num),
  menu_type = VALUES(menu_type),
  perms = VALUES(perms);

-- ---------------------------------------------------------------------
-- 2) 角色授权：仅系统管理员（citms_admin）
-- ---------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN (SELECT 2109 AS menu_id UNION ALL SELECT 2110 UNION ALL SELECT 2111 UNION ALL SELECT 2112) m
WHERE r.role_key = 'citms_admin'
ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);

-- ---------------------------------------------------------------------
-- 3) Defensive cleanup：其它 citms 角色一律不持有删除位
--    （含 citms_reporter —— D-04「删除仅管理员」）
-- ---------------------------------------------------------------------
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE m.menu_id IN (2109, 2110, 2111, 2112)
  AND r.role_key <> 'citms_admin';

-- =====================================================================
-- 校验（可选）：
-- SELECT m.menu_id, m.menu_name, m.parent_id, m.menu_type, m.perms,
--        GROUP_CONCAT(r.role_key ORDER BY r.role_key) AS roles
-- FROM sys_menu m
-- LEFT JOIN sys_role_menu rm ON rm.menu_id = m.menu_id
-- LEFT JOIN sys_role r ON r.role_id = rm.role_id
-- WHERE m.menu_id IN (2109, 2110, 2111, 2112)
-- GROUP BY m.menu_id, m.menu_name, m.parent_id, m.menu_type, m.perms;
--
-- 回滚：
-- DELETE FROM sys_role_menu WHERE menu_id IN (2109, 2110, 2111, 2112);
-- DELETE FROM sys_menu WHERE menu_id IN (2109, 2110, 2111, 2112);
-- =====================================================================
