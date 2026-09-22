-- =====================================================================
-- P9-1 公告类型管理：菜单 + 权限授权
-- 目标库：ry（MySQL 5.7 @ 3307）
-- 说明：
--   将原「通知公告」(menu_id 2016, type C) 升级为目录 (type M)，
--   新增子菜单：公告管理 (2029) + 公告类型 (2030)。
--   权限标识：
--     · 公告管理 → citms:notice:list（沿用，读权限）
--     · 公告类型 → citms:notice:type（新增，类型 CRUD）
--   角色授权：
--     · citms_reporter(11) / citms_auditor(12)：公告管理 + 公告类型
--     · citms_analyst(13) / citms_leader(14) / citms_viewer(15)：仅公告管理
--     · admin：全部（Shiro 直接放行，无需 sys_role_menu）
--
--   幂等：ON DUPLICATE KEY UPDATE，可重复执行。
--   前置：p1_03_menu_org_user.sql 已建 menu_id 2016 (type C)。
--   注意：RuoYi 4.8.3 sys_menu 用 url/target（非 path/component）。
-- =====================================================================

USE ry;

-- 1) 升级 2016 为目录（M），url 改 #，perms 清空
UPDATE sys_menu
SET menu_name = '通知公告',
    parent_id = 2000,
    order_num = 6,
    url = '#',
    target = '',
    menu_type = 'M',
    visible = '0',
    perms = '',
    icon = 'fa fa-bullhorn'
WHERE menu_id = 2016;

-- 2) 新增子菜单：公告管理 (2029)
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2029, '公告管理', 2016, 1, '/citms/notice', '_self', 'C', '0', '1', 'citms:notice:list', 'fa fa-bell', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  order_num = VALUES(order_num),
  url = VALUES(url),
  menu_type = VALUES(menu_type),
  perms = VALUES(perms);

-- 3) 新增子菜单：公告类型 (2030)
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2030, '公告类型', 2016, 2, '/citms/notice/type', '_self', 'C', '0', '1', 'citms:notice:type', 'fa fa-list', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  order_num = VALUES(order_num),
  url = VALUES(url),
  menu_type = VALUES(menu_type),
  perms = VALUES(perms);

-- 4) 角色授权：公告管理 (2029) → admin_citms + reporter(11) + auditor(12) + analyst(13) + leader(14) + viewer(15)
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 2029
FROM sys_role r
WHERE r.role_key IN ('citms_admin','citms_reporter','citms_auditor','citms_analyst','citms_leader','citms_viewer')
ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);

-- 5) 角色授权：公告类型 (2030) → admin_citms + reporter(11) + auditor(12)
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 2030
FROM sys_role r
WHERE r.role_key IN ('citms_admin','citms_reporter','citms_auditor')
ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);

-- 6) 清理旧授权：移除直接指向 2016（现为 M 目录）的 role_menu 行
DELETE FROM sys_role_menu WHERE menu_id = 2016;

-- =====================================================================
-- 校验（可选）：
-- SELECT m.menu_id, m.menu_name, m.menu_type, m.perms, r.role_key
-- FROM sys_menu m
-- LEFT JOIN sys_role_menu rm ON rm.menu_id = m.menu_id
-- LEFT JOIN sys_role r ON r.role_id = rm.role_id
-- WHERE m.menu_id IN (2016, 2029, 2030)
-- ORDER BY m.menu_id, r.role_key;
-- =====================================================================
