-- =====================================================================
-- P9-2 消息中心：菜单 + 权限授权
-- 目标库：ry（MySQL 5.7 @ 3307）
-- 说明：
--   新增「消息中心」(menu_id 2031) 作为 2016 通知公告目录的子菜单。
--   权限标识：
--     · citms:message:list → 查看消息列表 + 未读数
--     · citms:message:read → 标记已读 / 全部已读
--   角色授权：所有 citms 角色（admin/reporter/auditor/analyst/leader/viewer）
--
--   幂等：ON DUPLICATE KEY UPDATE，可重复执行。
--   前置：p9_01_01_notice_type_menu.sql 已将 2016 升级为 M 目录。
-- =====================================================================

USE ry;

-- 1) 新增子菜单：消息中心 (2031)
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2031, '消息中心', 2016, 3, '/citms/message', '_self', 'C', '0', '1', 'citms:message:list', 'fa fa-envelope-o', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  order_num = VALUES(order_num),
  url = VALUES(url),
  menu_type = VALUES(menu_type),
  perms = VALUES(perms);

-- 2) 新增权限按钮：标记已读 (2032) — 挂在消息中心下
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2032, '消息已读', 2031, 1, '#', '_self', 'F', '0', '1', 'citms:message:read', '', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  perms = VALUES(perms);

-- 3) 角色授权：消息中心 (2031) + 已读按钮 (2032) → all citms roles
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN (SELECT 2031 AS menu_id UNION ALL SELECT 2032) m
WHERE r.role_key IN ('citms_admin','citms_reporter','citms_auditor','citms_analyst','citms_leader','citms_viewer')
ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);

-- =====================================================================
-- 校验（可选）：
-- SELECT m.menu_id, m.menu_name, m.menu_type, m.perms, GROUP_CONCAT(r.role_key) as roles
-- FROM sys_menu m
-- LEFT JOIN sys_role_menu rm ON rm.menu_id = m.menu_id
-- LEFT JOIN sys_role r ON r.role_id = rm.role_id
-- WHERE m.menu_id = 2031
-- GROUP BY m.menu_id;
-- =====================================================================
